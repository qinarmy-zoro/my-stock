package io.zoro.stock.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.SuspensionSource;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/// `AkToolsClient` 的默认实现：基于 JDK `HttpClient` 的 HTTP 传输层。
///
/// ## 职责
/// - 拼装 `{base-url}/{apiName}?query` 并执行 GET 请求；
/// - 用公平信号量限制并发，用最后请求时间戳限制最小请求间隔；
/// - 对 5xx / 429 / IO 异常做指数退避重试；
/// - 把响应体解析为扁平对象数组。
///
/// ## 注意事项
/// - 限流信号量和最后请求时间戳是实例级共享状态，本 Bean 必须保持单例；
/// - `ObjectMapper` 配置完成后线程安全，可被并发请求复用；
/// - 重试只在传输层发生，解析失败不重试。
@Component("akToolsClient")
public class AkToolsClientImpl implements AkToolsClient {

    private static final Logger LOG = LoggerFactory.getLogger(AkToolsClientImpl.class);

    /// 每次 AKTools 调用在判定失败前的尝试次数。
    private static final int MAX_ATTEMPTS = 4;

    /// 每次重试 AKTools 调用的基础退避时间；每多试一次翻倍。
    private static final long RETRY_BASE_MILLIS = 1000L;

    /// 巨潮单次公告查询上限约 3000 行，因此饱和窗口必须拆分。
    private static final int ANNOUNCEMENT_WINDOW_LIMIT = 2500;

    private final AkToolsProperties properties;

    private final ObjectMapper objectMapper;

    private final HttpClient httpClient;

    private final Semaphore semaphore;

    private final AtomicLong lastRequestMillis = new AtomicLong(0L);

    /// 东方财富 K 线接口的限流截止时间；在此之前直接走腾讯。
    private volatile @Nullable Instant eastmoneyCandleBlockedUntil;

    public AkToolsClientImpl(AkToolsProperties properties) {
        this.properties = properties;
        this.objectMapper = new ObjectMapper();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout)
                .build();
        this.semaphore = new Semaphore(Math.max(1, properties.concurrency), true);
    }

    /*################################## business api ##################################*/

    @Override
    public List<AkStockInfo> stockList() {
        final List<AkStockInfo> rows;
        rows = new ArrayList<>(5888);
        rows.addAll(fetchStockList("stock_info_sh_name_code", Map.of("symbol", "主板A股"), Exchange.SH));
        rows.addAll(fetchStockList("stock_info_sh_name_code", Map.of("symbol", "科创板"), Exchange.SH));
        rows.addAll(fetchStockList("stock_info_sz_name_code", Map.of("symbol", "A股列表"), Exchange.SZ));
        rows.addAll(fetchStockList("stock_info_bj_name_code", Map.of(), Exchange.BJ));
        return rows;
    }

    @Override
    public List<AkDelistedStockInfo> delistedStocks() {

        final Set<AkDelistedStockInfo> shSet, szSet;
        shSet = fetchDelistedStocks("stock_info_sh_delist", Map.of("symbol", "全部"), Exchange.SH);
        szSet = fetchDelistedStocks("stock_info_sz_delist", Map.of("symbol", "终止上市公司"), Exchange.SZ);
        final List<AkDelistedStockInfo> rows;
        rows = new ArrayList<>(shSet.size() + szSet.size());
        rows.addAll(shSet);
        rows.addAll(szSet);
        return rows;
    }

    @Override
    public List<AkSuspensionInfo> suspendedStocks(LocalDate date) {
        final String dateText;
        dateText = date.format(DateTimeFormatter.BASIC_ISO_DATE);

        final Set<AkSuspensionInfo> set;
        set = fetchEastmoneySuspensions(dateText);


        final List<AkSuspensionInfo> rows;
        rows = new ArrayList<>(set.size());

        rows.addAll(set);
        rows.sort(Comparator.comparing(AkSuspensionInfo::getSequenceForSort));
        return rows;
    }

    @Override
    public List<AkDailyCandleInfo> dailyCandles(Exchange exchange, String code,
                                                LocalDate startDate, LocalDate endDate) {
        final Instant blockedUntil;
        blockedUntil = this.eastmoneyCandleBlockedUntil;

        final List<AkDailyCandleInfo> rows;
        if (blockedUntil != null && Instant.now().isBefore(blockedUntil)) {
            rows = txDailyCandles(exchange, code, startDate, endDate);
        } else {
            rows = emOrTxDailyCandles(exchange, code, startDate, endDate);
        }

        return rows;
    }

    /// 优先请求东方财富；限流时记录冷却时间并改用腾讯。
    ///
    /// @see AkToolsClientImpl#dailyCandles
    private List<AkDailyCandleInfo> emOrTxDailyCandles(Exchange exchange, String code,
                                                       LocalDate startDate, LocalDate endDate) {
        List<AkDailyCandleInfo> rows;
        try {
            rows = emDailyCandles(exchange, code, startDate, endDate);
        } catch (AkToolsRateLimitException e) {
            final Instant until;
            until = Instant.now().plus(this.properties.eastmoneyCandleCooldown);
            this.eastmoneyCandleBlockedUntil = until;

            LOG.warn("Eastmoney candle API rate limited, using Tencent until {}: {}",
                    until, e.getMessage());
            rows = txDailyCandles(exchange, code, startDate, endDate);
        }

        return rows;
    }

    /// 从东方财富拉取不复权日线。
    ///
    /// @see AkToolsClientImpl#dailyCandles
    private List<AkDailyCandleInfo> emDailyCandles(Exchange exchange, String code,
                                                   LocalDate startDate, LocalDate endDate) {
        final Map<String, Object> query;
        query = Map.of(
                "symbol", code,
                "period", "daily",
                "start_date", startDate.format(DateTimeFormatter.BASIC_ISO_DATE),
                "end_date", endDate.format(DateTimeFormatter.BASIC_ISO_DATE),
                "adjust", "");

        return getArray("stock_zh_a_hist_em", query).stream()
                .map(row -> toEmCandleInfo(row, exchange, code))
                .toList();
    }

    /// 东方财富限流时改用腾讯接口；成交量由股换算为手，换手率由小数换算为百分比。
    ///
    /// @see AkToolsClientImpl#dailyCandles
    private List<AkDailyCandleInfo> txDailyCandles(Exchange exchange, String code,
                                                   LocalDate startDate, LocalDate endDate) {
        final String prefix;
        prefix = exchange.name().toLowerCase(Locale.ROOT);

        final LocalDate fetchStartDate;
        fetchStartDate = startDate.minusDays(14);

        final Map<String, Object> query;
        query = Map.of(
                "symbol", prefix + code,
                "start_date", fetchStartDate.format(DateTimeFormatter.BASIC_ISO_DATE),
                "end_date", endDate.format(DateTimeFormatter.BASIC_ISO_DATE),
                "adjust", "");

        final List<Map<String, Object>> rows;
        rows = getArray("stock_zh_a_hist_tx", query);

        final List<AkDailyCandleInfo> result;
        result = new ArrayList<>(rows.size());
        BigDecimal previousClose;
        previousClose = null;

        for (Map<String, Object> row : rows) {
            final AkDailyCandleInfo info;
            info = toTxCandleInfo(row, exchange, code);

            if (info.date == null) {
                continue;
            }

            final BigDecimal close;
            close = info.close;
            if (info.date.isBefore(startDate)) {
                if (close != null) {
                    previousClose = close;
                }
                continue;
            }

            if (previousClose != null && close != null) {
                info.changeAmount = close.subtract(previousClose);
                info.changePct = info.changeAmount.multiply(BigDecimal.valueOf(100))
                        .divide(previousClose, 4, RoundingMode.HALF_UP);

                if (info.high != null && info.low != null) {
                    info.amplitude = info.high.subtract(info.low).multiply(BigDecimal.valueOf(100))
                            .divide(previousClose, 4, RoundingMode.HALF_UP);
                }
            }

            if (close != null) {
                previousClose = close;
            }
            result.add(info);
        } // loop

        return result;
    }

    @Override
    public List<Map<String, Object>> companyProfile(String code) {
        return getArray("stock_profile_cninfo", Map.of("symbol", code));
    }

    @Override
    public List<Map<String, Object>> stockIpoInfo(String code) {
        return getArray("stock_ipo_info", Map.of("symbol", code));
    }

    @Override
    public List<Map<String, Object>> mainBusiness(String code) {
        return getArray("stock_zyjs_ths", Map.of("symbol", code));
    }

    @Override
    public List<Map<String, Object>> businessSegment(String code) {
        return getArray("stock_zygc_em", Map.of("symbol", SyncConstants.marketPrefix(code) + code));
    }

    @Override
    public List<Map<String, Object>> mainHolders(String code) {
        return getArray("stock_main_stock_holder", Map.of("symbol", code));
    }

    @Override
    public List<Map<String, Object>> controlHolders(String category) {
        return getArray("stock_hold_control_cninfo", Map.of("symbol", category));
    }

    @Override
    public List<Map<String, Object>> announcements(String code, LocalDate startDate, LocalDate endDate) {
        final List<Map<String, Object>> rows;
        rows = new ArrayList<>();

        collectAnnouncements(code, startDate, endDate, rows);
        return rows;
    }

    /// @see AkToolsClientImpl#stockList
    private List<AkStockInfo> fetchStockList(String apiName, Map<String, Object> query, Exchange exchange) {
        return getArray(apiName, query).stream()
                .map(row -> toStockInfo(row, exchange))
                .toList();
    }

    /// @see AkToolsClientImpl#fetchStockList
    private AkStockInfo toStockInfo(Map<String, Object> row, Exchange exchange) {
        final AkStockInfo info;
        info = new AkStockInfo();

        info.exchange = exchange;
        info.code = AkToolsRowReader.str(row, "证券代码", "A股代码");
        info.name = AkToolsRowReader.str(row, "证券简称", "A股简称");

        info.securityFullName = AkToolsRowReader.str(row, "证券全称");
        info.companyShortName = AkToolsRowReader.str(row, "公司简称");
        info.companyFullName = AkToolsRowReader.str(row, "公司全称", "证券全称");
        info.board = AkToolsRowReader.str(row, "板块");

        info.listingDate = AkToolsRowReader.date(row, "上市日期", "A股上市日期");

        final BigDecimal totalShares;
        totalShares = AkToolsRowReader.decimal(row, "总股本", "A股总股本");
        if (totalShares != null) {
            info.totalShares = totalShares.longValue();
        }

        final BigDecimal floatingShares;
        floatingShares = AkToolsRowReader.decimal(row, "流通股本", "A股流通股本");
        if (floatingShares != null) {
            info.floatingShares = floatingShares.longValue();
        }

        info.industry = AkToolsRowReader.str(row, "所属行业");
        info.area = AkToolsRowReader.str(row, "地区");
        info.reportDate = AkToolsRowReader.date(row, "报告日期");

        return info;
    }

    /// @see AkToolsClientImpl#delistedStocks
    private Set<AkDelistedStockInfo> fetchDelistedStocks(String apiName, Map<String, Object> query,
                                                          Exchange exchange) {
        return getArray(apiName, query).stream()
                .map(row -> toDelistedStockInfo(row, exchange))
                .collect(Collectors.toSet());
    }

    /// @see AkToolsClientImpl#fetchDelistedStocks
    private AkDelistedStockInfo toDelistedStockInfo(Map<String, Object> row, Exchange exchange) {
        final AkDelistedStockInfo info;
        info = new AkDelistedStockInfo();

        info.exchange = exchange;
        info.code = AkToolsRowReader.str(row, "公司代码", "证券代码");
        info.name = AkToolsRowReader.str(row, "公司简称", "证券简称");

        info.listingDate = AkToolsRowReader.date(row, "上市日期");
        info.delistingDate = AkToolsRowReader.date(row, "暂停上市日期", "终止上市日期");

        return info;
    }

    /// 上游可能返回重复的 `(exchange, code)`，在客户端边界按业务键去重。
    ///
    /// @see AkToolsClientImpl#delistedStocks
    private static List<AkDelistedStockInfo> deduplicateDelisted(List<AkDelistedStockInfo> rows) {
        final Map<AkDelistedStockInfo, AkDelistedStockInfo> unique;
        unique = new LinkedHashMap<>(rows.size());

        for (AkDelistedStockInfo info : rows) {
            final AkDelistedStockInfo existing;
            existing = unique.putIfAbsent(info, info);
            if (existing != null) {
                if (existing.name == null) {
                    existing.name = info.name;
                }
                if (existing.listingDate == null) {
                    existing.listingDate = info.listingDate;
                }
                if (existing.delistingDate == null) {
                    existing.delistingDate = info.delistingDate;
                }
            }
        } // loop

        return new ArrayList<>(unique.values());
    }

    /// 上游可能返回重复的 `(exchange, code, suspendStartDate)`，在客户端边界去重。
    ///
    /// @see AkToolsClientImpl#suspendedStocks
    private static List<AkSuspensionInfo> deduplicateSuspensions(List<AkSuspensionInfo> rows) {
        final Map<AkSuspensionInfo, AkSuspensionInfo> unique;
        unique = new LinkedHashMap<>(rows.size());

        for (AkSuspensionInfo info : rows) {
            final AkSuspensionInfo existing;
            existing = unique.putIfAbsent(info, info);
            if (existing != null) {
                if (existing.name == null) {
                    existing.name = info.name;
                }
                if (existing.suspendEndDate == null) {
                    existing.suspendEndDate = info.suspendEndDate;
                }
                if (existing.expectedResumeDate == null) {
                    existing.expectedResumeDate = info.expectedResumeDate;
                }
                if (existing.suspendPeriod == null) {
                    existing.suspendPeriod = info.suspendPeriod;
                }
                if (existing.suspendReason == null) {
                    existing.suspendReason = info.suspendReason;
                }
                if (existing.market == null) {
                    existing.market = info.market;
                }
            }
        } // loop

        return new ArrayList<>(unique.values());
    }

    /// @see AkToolsClientImpl#suspendedStocks
    private Set<AkSuspensionInfo> fetchEastmoneySuspensions(String dateText) {
        return getArray("stock_tfp_em", Map.of("date", dateText)).stream()
                .map(this::toEastmoneySuspensionInfo)
                .collect(Collectors.toSet());
    }

    /// @see AkToolsClientImpl#fetchEastmoneySuspensions
    private AkSuspensionInfo toEastmoneySuspensionInfo(Map<String, Object> row) {
        final AkSuspensionInfo info;
        info = new AkSuspensionInfo();

        info.source = SuspensionSource.EASTMONEY;

        final BigDecimal sequence;
        sequence = AkToolsRowReader.decimal(row, "序号");
        if (sequence != null) {
            info.sequence = sequence.longValue();
        }

        info.code = AkToolsRowReader.str(row, "代码");
        info.name = AkToolsRowReader.str(row, "名称");

        info.suspendStartDate = AkToolsRowReader.date(row, "停牌时间");
        info.suspendEndDate = AkToolsRowReader.date(row, "停牌截止时间");
        info.suspendPeriod = AkToolsRowReader.str(row, "停牌期限");
        info.suspendReason = AkToolsRowReader.str(row, "停牌原因");

        info.market = AkToolsRowReader.str(row, "所属市场");
        info.exchange = exchangeOf(info.market);
        info.expectedResumeDate = AkToolsRowReader.date(row, "预计复牌时间");

        return info;
    }

    /// @see AkToolsClientImpl#announcements
    /// @see AkToolsClientImpl#collectAnnouncements
    private void collectAnnouncements(String code, LocalDate startDate, LocalDate endDate,
                                      List<Map<String, Object>> rows) {
        final Map<String, Object> query;
        query = Map.of(
                "symbol", code,
                "market", "沪深京",
                "start_date", startDate.format(DateTimeFormatter.BASIC_ISO_DATE),
                "end_date", endDate.format(DateTimeFormatter.BASIC_ISO_DATE));

        final List<Map<String, Object>> window;
        window = getArray("stock_zh_a_disclosure_report_cninfo", query);

        final long days;
        days = ChronoUnit.DAYS.between(startDate, endDate);

        if (window.size() < ANNOUNCEMENT_WINDOW_LIMIT || days <= 0L) {
            rows.addAll(window);

            return;
        }

        final LocalDate middle;
        middle = startDate.plusDays(days / 2);

        collectAnnouncements(code, startDate, middle, rows);
        collectAnnouncements(code, middle.plusDays(1), endDate, rows);
    }

    /*################################## transport ##################################*/

    /// 执行一次原始 GET 请求，把响应解析为扁平对象数组。
    ///
    /// 传输层实现细节，仅限本类内部使用：拼 URL、限流、重试、解析都在这里收口，
    /// 不向接口契约暴露。
    ///
    /// @param apiName akshare 接口名（相对路径）
    /// @param query   查询参数，可为 `null`
    /// @return 解析后的行列表，永不为 `null`
    /// @see AkToolsClientImpl#dailyCandle
    /// @see AkToolsClientImpl#companyProfile
    /// @see AkToolsClientImpl#stockIpoInfo
    /// @see AkToolsClientImpl#mainBusiness
    /// @see AkToolsClientImpl#businessSegment
    private List<Map<String, Object>> getArray(String apiName, Map<String, Object> query) {
        semaphore.acquireUninterruptibly();

        try {
            final String url;
            url = buildUrl(apiName, query);
            final HttpRequest request;
            request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(properties.readTimeout)
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            return fetchArray(apiName, url, request);
        } finally {
            semaphore.release();
        }
    }

    /// 发送一次请求，对瞬时的上游失败按指数退避重试。
    ///
    /// HTTP 429 从不重试：东方财富的限流需要数分钟才能恢复，重复调用会延长限流时间。
    /// 其余 5xx 响应会重试。
    ///
    /// 巨潮不可达（上游响应体为空或非 JSON）时 AKTools 返回 `502`，这通常是瞬时问题；
    /// 若不重试，一次全市场同步会丢失大部分股票。
    ///
    /// @see AkToolsClientImpl#getArray
    private List<Map<String, Object>> fetchArray(String apiName, String url, HttpRequest request) {
        List<Map<String, Object>> rows;
        rows = null;
        String lastError;
        lastError = null;

        for (int attempt = 1; attempt <= MAX_ATTEMPTS && rows == null; attempt++) {
            final FetchAttempt attempted;
            attempted = fetchOnce(apiName, url, request, attempt);

            rows = attempted.rows();
            lastError = attempted.error();
        } // loop

        if (rows == null) {
            throw new AkToolsException(String.format("AKTools %s failed after %d attempts: %s (%s)",
                    apiName, MAX_ATTEMPTS, lastError, url));
        }

        return rows;
    }

    /// 发送一次请求；可重试的失败以返回值形式带回，致命失败直接抛出。
    ///
    /// @see AkToolsClientImpl#fetchArray
    private FetchAttempt fetchOnce(String apiName, String url, HttpRequest request, int attempt) {
        throttle();
        FetchAttempt result;

        try {
            final HttpResponse<String> response;
            response = httpClient.send(request,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

            final int status;
            status = response.statusCode();

            if (status / 100 == 2) {
                result = new FetchAttempt(parseArray(apiName, response.body()), null);
            } else if (status == 429) {
                throw new AkToolsRateLimitException(String.format(
                        "AKTools %s rate limited: HTTP 429: %s", apiName, truncate(response.body())));
            } else if (status >= 500) {
                final String error;
                error = "HTTP " + status + ": " + truncate(response.body());

                backoff(attempt, error);
                result = new FetchAttempt(null, error);
            } else {
                throw new AkToolsException(String.format("AKTools %s returned HTTP %s: %s",
                        apiName, status, truncate(response.body())));
            }
        } catch (IOException e) {
            final String error;
            error = "request failed: " + e.getMessage();

            backoff(attempt, error);
            result = new FetchAttempt(null, error);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AkToolsException("AKTools request interrupted: " + url, e);
        }

        return result;
    }

    /// 把一次响应体解析为扁平行列表。
    ///
    /// @see AkToolsClientImpl#fetchOnce
    private List<Map<String, Object>> parseArray(String apiName, String body) {
        if (body == null || body.isBlank()) {
            return List.of();
        }

        final JsonNode node;
        try {
            node = objectMapper.readTree(body);
        } catch (IOException e) {
            throw new AkToolsException("AKTools returned non-JSON payload for " + apiName, e);
        }

        if (!node.isArray()) {
            throw new AkToolsException(String.format("AKTools %s returned non-array payload: %s",
                    apiName, truncate(body)));
        }

        final List<Map<String, Object>> parsed;
        parsed = objectMapper.convertValue(node,
                new TypeReference<List<Map<String, Object>>>() {
                });

        if (parsed == null) {
            return List.of();
        }

        return parsed;
    }

    /// @see AkToolsClientImpl#fetchOnce
    private void throttle() {
        final long interval;
        interval = properties.requestIntervalMs;

        if (interval <= 0L) {
            return;
        }

        final long last;
        last = lastRequestMillis.get();

        final long now;
        now = System.currentTimeMillis();

        final long wait;
        wait = last + interval - now;

        if (wait > 0L) {
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        lastRequestMillis.set(System.currentTimeMillis());
    }

    /// @see AkToolsClientImpl#getArray
    private String buildUrl(String apiName, Map<String, Object> query) {
        final StringBuilder url;
        url = new StringBuilder(properties.baseUrl);

        if (!properties.baseUrl.endsWith("/")) {
            url.append('/');
        }

        url.append(apiName);

        if (query != null && !query.isEmpty()) {
            char sep = '?';

            for (Map.Entry<String, Object> entry : query.entrySet()) {
                final Object value;
                value = entry.getValue();

                if (value == null) {
                    continue;
                }

                url.append(sep)
                        .append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                        .append('=')
                        .append(URLEncoder.encode(String.valueOf(value), StandardCharsets.UTF_8));
                sep = '&';
            } // loop
        }

        return url.toString();
    }

    /// 在下次尝试前休眠；最后一次尝试直接返回。
    ///
    /// @see AkToolsClientImpl#fetchOnce
    private static void backoff(int attempt, String reason) {
        if (attempt >= MAX_ATTEMPTS) {
            return;
        }

        final long delay;
        delay = RETRY_BASE_MILLIS << (attempt - 1);

        LOG.warn("AKTools request failed (attempt {}/{}): {}, retrying in {} ms",

                attempt, MAX_ATTEMPTS, reason, delay);

        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /// @see AkToolsClientImpl#fetchOnce
    /// @see AkToolsClientImpl#parseArray
    private static String truncate(String text) {
        if (text == null) {
            return "";
        }

        if (text.length() <= 500) {
            return text;
        }

        return text.substring(0, 500) + "...";
    }

    /// @see AkToolsClientImpl#toEastmoneySuspensionInfo
    private static @Nullable Exchange exchangeOf(@Nullable String value) {
        final Exchange exchange;
        if (value == null || "NQ".equals(value)) {
            exchange = null;
        } else if ("SH".equals(value) || value.startsWith("上交所")) {
            exchange = Exchange.SH;
        } else if ("SZ".equals(value) || value.startsWith("深交所")) {
            exchange = Exchange.SZ;
        } else if ("BJ".equals(value) || value.startsWith("北交所")) {
            exchange = Exchange.BJ;
        } else {
            exchange = null;
        }

        return exchange;
    }

    /// @see AkToolsClientImpl#txDailyCandles
    private static AkDailyCandleInfo toTxCandleInfo(Map<String, Object> row, Exchange exchange,
                                                    String code) {
        final AkDailyCandleInfo info;
        info = new AkDailyCandleInfo();

        info.code = code;
        info.exchange = exchange;
        info.date = AkToolsRowReader.date(row, "date");
        info.open = AkToolsRowReader.decimal(row, "open");

        info.close = AkToolsRowReader.decimal(row, "close");
        info.high = AkToolsRowReader.decimal(row, "high");
        info.low = AkToolsRowReader.decimal(row, "low");
        info.amount = AkToolsRowReader.decimal(row, "amount");

        final BigDecimal shares;
        shares = AkToolsRowReader.decimal(row, "volume");
        if (shares != null) {
            info.volume = shares.divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP).longValue();
        }

        final BigDecimal turnover;
        turnover = AkToolsRowReader.decimal(row, "turnover");
        if (turnover != null) {
            info.turnoverRate = turnover.multiply(BigDecimal.valueOf(100));
        }

        return info;
    }

    /// @see AkToolsClientImpl#dailyCandles
    private static AkDailyCandleInfo toEmCandleInfo(Map<String, Object> row, Exchange exchange,
                                                    String code) {
        final AkDailyCandleInfo info;
        info = new AkDailyCandleInfo();

        info.code = AkToolsRowReader.str(row, "股票代码", "代码");
        if (info.code == null) {
            info.code = code;
        }

        final Exchange parsedExchange;
        parsedExchange = SyncConstants.exchangeOf(info.code);
        if (parsedExchange != exchange) {
            throw new IllegalArgumentException(String.format(
                    "stock code %s belongs to %s, expected %s", info.code, parsedExchange, exchange));
        }
        info.exchange = exchange;
        info.date = AkToolsRowReader.date(row, "日期");
        info.open = AkToolsRowReader.decimal(row, "开盘");
        info.close = AkToolsRowReader.decimal(row, "收盘");

        info.high = AkToolsRowReader.decimal(row, "最高");
        info.low = AkToolsRowReader.decimal(row, "最低");

        final BigDecimal volume;
        volume = AkToolsRowReader.decimal(row, "成交量");
        info.volume = volume == null ? null : volume.longValue();
        info.amount = AkToolsRowReader.decimal(row, "成交额");

        info.amplitude = AkToolsRowReader.decimal(row, "振幅");
        info.changePct = AkToolsRowReader.decimal(row, "涨跌幅");
        info.changeAmount = AkToolsRowReader.decimal(row, "涨跌额");
        info.turnoverRate = AkToolsRowReader.decimal(row, "换手率");

        return info;
    }


    /// 一次传输尝试的结果；成功时 `error` 为 `null`。
    ///
    /// @see AkToolsClientImpl#fetchOnce
    private record FetchAttempt(List<Map<String, Object>> rows, String error) {
    }
}
