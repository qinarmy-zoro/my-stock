package io.zoro.stock.support;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicLong;

/// HTTP client for the **AKTools public API**.
///
/// <p>AKTools exposes akshare functions as `GET /api/public/{function}` and returns a JSON array
/// of flat objects whose keys are the original Chinese column names. This client keeps the raw
/// rows as `List<Map<String, Object>>` and offers tolerant readers because akshare column names
/// change between releases.</p>
///
/// ### Throttling
/// A semaphore limits concurrent requests to `stock.aktools.concurrency`, and a minimal interval
/// (`stock.aktools.request-interval-ms`) is enforced between two consecutive requests.
///
/// ### Example
/// ```java
/// List<Map<String, Object>> rows = client.getArray("stock_info_a_code_name", Map.of());
/// ```
@Component
public class AkToolsClient {

    private static final Logger LOG = LoggerFactory.getLogger(AkToolsClient.class);

    private static final DateTimeFormatter DATE_TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private static final DateTimeFormatter DATE_TIME_MINUTE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");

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

    public AkToolsClient(AkToolsProperties properties) {
        this.properties = properties;
        this.objectMapper = new ObjectMapper();
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout)
                .build();
        this.semaphore = new Semaphore(Math.max(1, properties.concurrency), true);
    }

    /*################################## business api ##################################*/

    /// Stock list (`stock_info_a_code_name`).
    public List<Map<String, Object>> stockList() {
        return getArray("stock_info_a_code_name", Map.of());
    }

    /// Daily qfq candle (`stock_zh_a_hist_tx`).
    ///
    /// <p>Tencent source is used instead of Eastmoney (`stock_zh_a_hist_em`), because Eastmoney
    /// rate-limits the whole IP after a few hundred calls, which blocks a full-market sync.</p>
    public List<Map<String, Object>> dailyCandle(String code, LocalDate startDate, LocalDate endDate) {
        final Map<String, Object> query = new LinkedHashMap<>();
        query.put("symbol", SyncConstants.marketPrefix(code) + code);
        query.put("start_date", startDate.format(DateTimeFormatter.BASIC_ISO_DATE));
        query.put("end_date", endDate.format(DateTimeFormatter.BASIC_ISO_DATE));
        query.put("adjust", "qfq");
        return getArray("stock_zh_a_hist_tx", query);
    }

    /// Company profile (`stock_profile_cninfo`).
    public List<Map<String, Object>> companyProfile(String code) {
        return getArray("stock_profile_cninfo", Map.of("symbol", code));
    }

    /// IPO issue info (`stock_ipo_info`, Sina). Returns `item` / `value` rows.
    public List<Map<String, Object>> stockIpoInfo(String code) {
        return getArray("stock_ipo_info", Map.of("symbol", code));
    }

    /// Main business introduction (`stock_zyjs_ths`).
    public List<Map<String, Object>> mainBusiness(String code) {
        return getArray("stock_zyjs_ths", Map.of("symbol", code));
    }

    /// Main business segment (`stock_zygc_em`).
    public List<Map<String, Object>> businessSegment(String code) {
        return getArray("stock_zygc_em", Map.of("symbol", SyncConstants.marketPrefix(code) + code));
    }

    /// Main stock holders (`stock_main_stock_holder`).
    public List<Map<String, Object>> mainHolders(String code) {
        return getArray("stock_main_stock_holder", Map.of("symbol", code));
    }

    /// Controlling holder statistics (`stock_hold_control_cninfo`).
    ///
    /// <p>The interface is **market wide**: `category` is one of
    /// `单独控制` / `实际控制人` / `一致行动人` / `家族控制` / `全部`, and every row carries
    /// its own `证券代码`. Call it once per run and group rows by code.</p>
    public List<Map<String, Object>> controlHolders(String category) {
        return getArray("stock_hold_control_cninfo", Map.of("symbol", category));
    }

    /// Announcement metadata (`stock_zh_a_disclosure_report_cninfo`).
    ///
    /// The upstream caps a single query at roughly 3000 rows and silently drops the oldest
    /// records, so a saturated date window is split in half and queried again.
    public List<Map<String, Object>> announcements(String code, LocalDate startDate, LocalDate endDate) {
        final List<Map<String, Object>> rows = new ArrayList<>();
        collectAnnouncements(code, startDate, endDate, rows);
        return rows;
    }

    private void collectAnnouncements(String code, LocalDate startDate, LocalDate endDate,
                                      List<Map<String, Object>> rows) {
        final Map<String, Object> query = new LinkedHashMap<>();
        query.put("symbol", code);
        query.put("market", "沪深京");
        query.put("start_date", startDate.format(DateTimeFormatter.BASIC_ISO_DATE));
        query.put("end_date", endDate.format(DateTimeFormatter.BASIC_ISO_DATE));
        final List<Map<String, Object>> window = getArray("stock_zh_a_disclosure_report_cninfo", query);
        final long days = ChronoUnit.DAYS.between(startDate, endDate);
        if (window.size() >= ANNOUNCEMENT_WINDOW_LIMIT && days > 0L) {
            final LocalDate middle = startDate.plusDays(days / 2);
            collectAnnouncements(code, startDate, middle, rows);
            collectAnnouncements(code, middle.plusDays(1), endDate, rows);
        } else {
            rows.addAll(window);
        }
    }

    /*################################## transport ##################################*/

    /// Execute a GET request and parse the response as a JSON array of objects.
    public List<Map<String, Object>> getArray(String apiName, Map<String, Object> query) {
        semaphore.acquireUninterruptibly();
        try {
            final String url = buildUrl(apiName, query);
            final HttpRequest request = HttpRequest.newBuilder(URI.create(url))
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
        List<Map<String, Object>> rows = null;
        String lastError = null;
        for (int attempt = 1; attempt <= MAX_ATTEMPTS && rows == null; attempt++) {
            throttle();
            try {
                final HttpResponse<String> response = httpClient.send(request,
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                final int status = response.statusCode();
                if (status / 100 == 2) {
                    rows = parseArray(apiName, response.body());
                } else if (status >= 500 || status == 429) {
                    lastError = "HTTP " + status + ": " + truncate(response.body());
                    backoff(attempt, lastError);
                } else {
                    throw new AkToolsException(String.format("AKTools %s returned HTTP %s: %s",
                            apiName, status, truncate(response.body())));
                }
            } catch (IOException e) {
                lastError = "request failed: " + e.getMessage();
                backoff(attempt, lastError);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new AkToolsException("AKTools request interrupted: " + url, e);
            }
        }
        if (rows == null) {
            throw new AkToolsException(String.format("AKTools %s failed after %d attempts: %s (%s)",
                    apiName, MAX_ATTEMPTS, lastError, url));
        }
        return rows;
    }

    /// Parses one response body into flat rows.
    private List<Map<String, Object>> parseArray(String apiName, String body) {
        final List<Map<String, Object>> rows;
        if (body == null || body.isBlank()) {
            rows = List.of();
        } else {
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
            final List<Map<String, Object>> parsed = objectMapper.convertValue(node,
                    new TypeReference<List<Map<String, Object>>>() {
                    });
            rows = parsed == null ? List.of() : parsed;
        }
        return rows;
    }

    /// Sleeps before the next attempt; the last attempt returns immediately.
    private static void backoff(int attempt, String reason) {
        if (attempt >= MAX_ATTEMPTS) {
            return;
        }
        final long delay = RETRY_BASE_MILLIS << (attempt - 1);
        LOG.warn("AKTools request failed (attempt {}/{}): {}, retrying in {} ms",
                attempt, MAX_ATTEMPTS, reason, delay);
        try {
            Thread.sleep(delay);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void throttle() {
        final long interval = properties.requestIntervalMs;
        if (interval <= 0L) {
            return;
        }
        final long last = lastRequestMillis.get();
        final long now = System.currentTimeMillis();
        final long wait = last + interval - now;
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
        final StringBuilder url = new StringBuilder(properties.baseUrl);
        if (!properties.baseUrl.endsWith("/")) {
            url.append('/');
        }
        url.append(apiName);
        if (query != null && !query.isEmpty()) {
            char sep = '?';
            for (Map.Entry<String, Object> entry : query.entrySet()) {
                final Object value = entry.getValue();
                if (value == null) {
                    continue;
                }
                url.append(sep)
                        .append(URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8))
                        .append('=')
                        .append(URLEncoder.encode(String.valueOf(value), StandardCharsets.UTF_8));
                sep = '&';
            }
        }
        return url.toString();
    }

    private static String truncate(String text) {
        if (text == null) {
            return "";
        }
        final String result;
        if (text.length() <= 500) {
            result = text;
        } else {
            result = text.substring(0, 500) + "...";
        }
        return result;
    }

    /*################################## tolerant readers ##################################*/

    /// Read the first non-blank string value among the given column names.
    public static String str(Map<String, Object> row, String... names) {
        for (String name : names) {
            final Object value = row.get(name);
            if (value == null) {
                continue;
            }
            final String text = String.valueOf(value).trim();
            if (!text.isEmpty() && !"None".equalsIgnoreCase(text) && !"-".equals(text) && !"--".equals(text)) {
                return text;
            }
        }
        return null;
    }

    /// Read a decimal value, stripping thousands separators, percent signs and currency units.
    public static BigDecimal decimal(Map<String, Object> row, String... names) {
        final String text = str(row, names);
        if (text == null) {
            return null;
        }
        final String cleaned = text.replace(",", "")
                .replace("%", "")
                .replace("元", "")
                .replace("股", "")
                .replace("万元", "0000")
                .trim();
        try {
            return new BigDecimal(cleaned);
        } catch (NumberFormatException e) {
            LOG.debug("cannot parse decimal '{}'", text);
            return null;
        }
    }

    /// Read a `LocalDate` value from `yyyy-MM-dd` or `yyyyMMdd`.
    public static LocalDate date(Map<String, Object> row, String... names) {
        final String text = str(row, names);
        if (text == null) {
            return null;
        }
        final String normalized;
        if (text.length() >= 10) {
            normalized = text.substring(0, 10);
        } else {
            normalized = text;
        }
        try {
            if (normalized.length() == 8 && normalized.chars().allMatch(Character::isDigit)) {
                return LocalDate.parse(normalized, DateTimeFormatter.BASIC_ISO_DATE);
            }
            return LocalDate.parse(normalized.replace('/', '-'), DATE_FMT);
        } catch (RuntimeException e) {
            LOG.debug("cannot parse date '{}'", text);
            return null;
        }
    }

    /// Read a `LocalDateTime` value, keeping minute precision when available.
    public static LocalDateTime dateTime(Map<String, Object> row, String... names) {
        final String text = str(row, names);
        if (text == null) {
            return null;
        }
        final String normalized = text.replace('/', '-').trim();
        final List<DateTimeFormatter> formatters = new ArrayList<>(4);
        formatters.add(DATE_TIME_FMT);
        formatters.add(DATE_TIME_MINUTE_FMT);
        for (DateTimeFormatter formatter : formatters) {
            try {
                return LocalDateTime.parse(normalized, formatter);
            } catch (RuntimeException ignored) {
                // try next
            }
        }
        try {
            final String dayPart;
            if (normalized.length() >= 10) {
                dayPart = normalized.substring(0, 10);
            } else {
                dayPart = normalized;
            }
            return LocalDate.parse(dayPart, DATE_FMT).atStartOfDay();
        } catch (RuntimeException e) {
            LOG.debug("cannot parse date-time '{}'", text);
            return null;
        }
    }

    /// Exception thrown when AKTools is unreachable or returns an unexpected payload.
    public static class AkToolsException extends IllegalStateException {

        public AkToolsException(String message) {
            super(message);
        }

        public AkToolsException(String message, Throwable cause) {
            super(message, cause);
        }

    }

}
