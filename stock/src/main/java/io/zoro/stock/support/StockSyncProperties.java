package io.zoro.stock.support;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.LocalDate;

/// Configuration properties for **synchronization scope and MinIO storage**.
///
/// ### Example
/// ```yaml
/// stock:
///   minio:
///     endpoint: http://127.0.0.1:9000
///     access-key: minioadmin
///     secret-key: minioadmin123
///     bucket: stock
///     pdf-prefix: announcement
///   sync:
///     candle-start-date: 1990-01-01
///     announcement-start-date: 1990-01-01
///     download-pdf: true
/// ```
///
/// ### Binding
/// `@ConfigurationProperties` 依赖 JavaBean 绑定，字段本身不会创建可绑定属性，
/// 因此这里按项目规范为 public 字段提供 getter/setter（见 code-style 第 8 节例外）。
@ConfigurationProperties(prefix = "stock")
public class StockSyncProperties {

    public Minio minio = new Minio();

    public Sync sync = new Sync();

    public Minio getMinio() {
        final Minio value;
        value = this.minio;
        return value;
    }

    public void setMinio(Minio minio) {
        this.minio = minio;
    }

    public Sync getSync() {
        final Sync value;
        value = this.sync;
        return value;
    }

    public void setSync(Sync sync) {
        this.sync = sync;
    }

    public static class Minio {

        public String endpoint = "http://127.0.0.1:9000";

        public String accessKey = "minioadmin";

        public String secretKey = "minioadmin123";

        public String bucket = "stock";

        public String pdfPrefix = "announcement";

        public String getEndpoint() {
            final String value;
            value = this.endpoint;
            return value;
        }

        public void setEndpoint(String endpoint) {
            this.endpoint = endpoint;
        }

        public String getAccessKey() {
            final String value;
            value = this.accessKey;
            return value;
        }

        public void setAccessKey(String accessKey) {
            this.accessKey = accessKey;
        }

        public String getSecretKey() {
            final String value;
            value = this.secretKey;
            return value;
        }

        public void setSecretKey(String secretKey) {
            this.secretKey = secretKey;
        }

        public String getBucket() {
            final String value;
            value = this.bucket;
            return value;
        }

        public void setBucket(String bucket) {
            this.bucket = bucket;
        }

        public String getPdfPrefix() {
            final String value;
            value = this.pdfPrefix;
            return value;
        }

        public void setPdfPrefix(String pdfPrefix) {
            this.pdfPrefix = pdfPrefix;
        }

    }

    public static class Sync {

        public LocalDate candleStartDate = LocalDate.of(1990, 1, 1);

        public LocalDate announcementStartDate = LocalDate.of(1990, 1, 1);

        public boolean downloadPdf = true;

        public LocalDate getCandleStartDate() {
            final LocalDate value;
            value = this.candleStartDate;
            return value;
        }

        public void setCandleStartDate(LocalDate candleStartDate) {
            this.candleStartDate = candleStartDate;
        }

        public LocalDate getAnnouncementStartDate() {
            final LocalDate value;
            value = this.announcementStartDate;
            return value;
        }

        public void setAnnouncementStartDate(LocalDate announcementStartDate) {
            this.announcementStartDate = announcementStartDate;
        }

        public boolean isDownloadPdf() {
            final boolean value;
            value = this.downloadPdf;
            return value;
        }

        public void setDownloadPdf(boolean downloadPdf) {
            this.downloadPdf = downloadPdf;
        }

    }

}
