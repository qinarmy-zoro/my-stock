package io.zoro.stock.config;

import io.minio.MinioClient;
import io.zoro.stock.support.MinioProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/// MinIO 客户端配置。
@Configuration
public class MinioConfiguration {

    @Bean
    public MinioClient minioClient(MinioProperties properties) {
        return MinioClient.builder()
                .endpoint(properties.endpoint)
                .credentials(properties.accessKey, properties.secretKey)
                .build();
    }

}
