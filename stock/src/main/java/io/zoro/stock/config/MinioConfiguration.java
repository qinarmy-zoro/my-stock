package io.zoro.stock.config;

import io.minio.BucketExistsArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.zoro.stock.support.StockSyncProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/// Spring configuration for the **MinIO object storage client**.
///
/// The announcement PDF bucket is created at startup when missing; a failure is logged and
/// does not prevent the application from starting (the synchronizer reports per-object errors).
@Configuration
public class MinioConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(MinioConfiguration.class);

    @Bean
    public MinioClient minioClient(StockSyncProperties properties) {
        final StockSyncProperties.Minio minio;
        minio = properties.minio;

        final MinioClient client;
        client = MinioClient.builder()
                .endpoint(minio.endpoint)
                .credentials(minio.accessKey, minio.secretKey)
                .build();

        try {
            final boolean exists;
            exists = client.bucketExists(BucketExistsArgs.builder()
                    .bucket(minio.bucket)
                    .build());

            if (!exists) {
                client.makeBucket(MakeBucketArgs.builder()
                        .bucket(minio.bucket)
                        .build());

                LOG.info("created MinIO bucket {}", minio.bucket);
            }
        } catch (Exception e) {
            LOG.warn("cannot ensure MinIO bucket {}: {}", minio.bucket, e.getMessage());
        }

        return client;
    }

}
