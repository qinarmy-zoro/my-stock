package io.zoro.stock.support;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/// Configuration properties for the **AKTools HTTP client**.
///
/// ### Example
/// ```yaml
/// stock:
///   aktools:
///     base-url: http://127.0.0.1:18080/api/public
///     connect-timeout: 10s
///     read-timeout: 120s
///     concurrency: 4
///     request-interval-ms: 200
///     eastmoney-candle-cooldown: 15m
/// ```
///
/// ### Binding
/// `@ConfigurationProperties` 依赖 JavaBean 绑定，字段本身不会创建可绑定属性，
/// 因此这里按项目规范为 public 字段提供 getter/setter（见 code-style 第 8 节例外）。
@ConfigurationProperties(prefix = "stock.aktools")
public class AkToolsProperties {

    public String baseUrl = "http://127.0.0.1:18080/api/public";

    public Duration connectTimeout = Duration.ofSeconds(10);

    public Duration readTimeout = Duration.ofSeconds(60);

    public int concurrency = 4;

    public long requestIntervalMs = 200L;

    public Duration eastmoneyCandleCooldown = Duration.ofMinutes(15);

    public String getBaseUrl() {
        final String value;
        value = this.baseUrl;
        return value;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public Duration getConnectTimeout() {
        final Duration value;
        value = this.connectTimeout;
        return value;
    }

    public void setConnectTimeout(Duration connectTimeout) {
        this.connectTimeout = connectTimeout;
    }

    public Duration getReadTimeout() {
        final Duration value;
        value = this.readTimeout;
        return value;
    }

    public void setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
    }

    public int getConcurrency() {
        final int value;
        value = this.concurrency;
        return value;
    }

    public void setConcurrency(int concurrency) {
        this.concurrency = concurrency;
    }

    public long getRequestIntervalMs() {
        final long value;
        value = this.requestIntervalMs;
        return value;
    }

    public void setRequestIntervalMs(long requestIntervalMs) {
        this.requestIntervalMs = requestIntervalMs;
    }

    public Duration getEastmoneyCandleCooldown() {
        final Duration value;
        value = this.eastmoneyCandleCooldown;
        return value;
    }

    public void setEastmoneyCandleCooldown(Duration eastmoneyCandleCooldown) {
        this.eastmoneyCandleCooldown = eastmoneyCandleCooldown;
    }
}
