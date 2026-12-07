package io.zoro.stock.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicLong;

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

    /// Attempts per AKTools call before the row is reported as failed.
    private static final int MAX_ATTEMPTS = 4;

    /// Base backoff for a retried AKTools call; doubles on every further attempt.
    private static final long RETRY_BASE_MILLIS = 1000L;

    /// CNINFO caps one disclosure query at about 3000 rows, so a saturated window must be split.
    private static final int ANNOUNCEMENT_WINDOW_LIMIT = 2500;

    private final AkToolsProperties properties;

    private final ObjectMapper objectMapper;

    private final HttpClient httpClient;

    private final Semaphore semaphore;

    private final AtomicLong lastRequestMillis = new AtomicLong(0L);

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
    public List<Map<String, Object>> stockList() {
        return getArray("stock_info_a_code_name", Map.of());
    }

    @Override
    public List<Map<String, Object>> dailyCandle(String code, LocalDate startDate, LocalDate endDate) {
        final Map<String, Object> query;
        query = new LinkedHashMap<>();

        query.put("symbol", SyncConstants.marketPrefix(code) + code);
        query.put("start_date", startDate.format(DateTimeFormatter.BASIC_ISO_DATE));
        query.put("end_date", endDate.format(DateTimeFormatter.BASIC_ISO_DATE));
        query.put("adjust", "qfq");
        return getArray("stock_zh_a_hist_tx", query);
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

    private void collectAnnouncements(String code, LocalDate startDate, LocalDate endDate,
                                      List<Map<String, Object>> rows) {
        final Map<String, Object> query;
        query = new LinkedHashMap<>();

        query.put("symbol", code);
        query.put("market", "沪深京");
        query.put("start_date", startDate.format(DateTimeFormatter.BASIC_ISO_DATE));
        query.put("end_date", endDate.format(DateTimeFormatter.BASIC_ISO_DATE));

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

    /// Sends one request, retrying transient upstream failures with exponential backoff.
    ///
    /// AKTools returns `502` when CNINFO cannot be reached (empty/non-JSON upstream body), which
    /// is usually momentary; without retries a full-market pass loses most stocks.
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

    /// Send one request; retryable failures are returned, fatal failures are thrown.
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
            } else if (status >= 500 || status == 429) {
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

    /// Outcome of one transport attempt; `error` is null on success.
    private record FetchAttempt(List<Map<String, Object>> rows, String error) {
    }

    /// Parses one response body into flat rows.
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

    /// Sleeps before the next attempt; the last attempt returns immediately.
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

    private static String truncate(String text) {
        if (text == null) {
            return "";
        }

        if (text.length() <= 500) {
            return text;
        }

        return text.substring(0, 500) + "...";
    }

}
