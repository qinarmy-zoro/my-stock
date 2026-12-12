package io.zoro.stock.support;

import org.springframework.boot.context.properties.ConfigurationProperties;

/// MinIO 对象存储配置。
///
/// ### 示例
/// ```yaml
/// stock:
///   minio:
///     endpoint: http://127.0.0.1:9000
///     access-key: minioadmin
///     secret-key: minioadmin
///     bucket: stock
/// ```
@ConfigurationProperties(prefix = "stock.minio")
public class MinioProperties {

    public String endpoint = "http://127.0.0.1:9000";

    public String accessKey = "minioadmin";

    public String secretKey = "minioadmin";

    public String bucket = "stock";

    public String getEndpoint() {
        return this.endpoint;
    }

    public void setEndpoint(String endpoint) {
        this.endpoint = endpoint;
    }

    public String getAccessKey() {
        return this.accessKey;
    }

    public void setAccessKey(String accessKey) {
        this.accessKey = accessKey;
    }

    public String getSecretKey() {
        return this.secretKey;
    }

    public void setSecretKey(String secretKey) {
        this.secretKey = secretKey;
    }

    public String getBucket() {
        return this.bucket;
    }

    public void setBucket(String bucket) {
        this.bucket = bucket;
    }

}
