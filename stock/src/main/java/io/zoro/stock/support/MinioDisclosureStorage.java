package io.zoro.stock.support;

import io.minio.*;
import io.zoro.stock.domain.Exchange;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/// 基于 MinIO 的公告 PDF 对象存储。
@Component("disclosureStorage")
public class MinioDisclosureStorage implements DisclosureStorage {

    private static final Logger LOG = LoggerFactory.getLogger(MinioDisclosureStorage.class);

    private final MinioClient minioClient;

    private final MinioProperties properties;

    private final Object monitor = new Object();

    private volatile boolean bucketReady;

    public MinioDisclosureStorage(MinioClient minioClient, MinioProperties properties) {
        this.minioClient = minioClient;
        this.properties = properties;
    }

    @Override
    public String upload(Exchange exchange, String code, LocalDate announcementDate,
                         String fileHash, byte[] content, @Nullable String contentType) {
        ensureBucket();

        final String objectName;
        objectName = String.format("disclosure/%s/%s/%s/%s.pdf",
                exchange.name().toLowerCase(Locale.ROOT),
                code.toLowerCase(Locale.ROOT),
                announcementDate.format(DateTimeFormatter.BASIC_ISO_DATE),
                fileHash);

        try {
            final StatObjectArgs statArgs;
            statArgs = StatObjectArgs.builder()
                    .bucket(this.properties.bucket)
                    .object(objectName)
                    .build();
            this.minioClient.statObject(statArgs);
            LOG.debug("MinIO 上传: {} 已存在", objectName);
            return objectName;
        } catch (Exception e) {
            // 对象不存在时继续上传；其它错误由 putObject 最终暴露。
        }

        final String putContentType;
        if (StringUtils.hasText(contentType)) {
            putContentType = contentType;
        } else {
            putContentType = "application/pdf";
        }

        final PutObjectArgs args;
        args = PutObjectArgs.builder()
                .bucket(this.properties.bucket)
                .object(objectName)
                .contentType(putContentType)
                .stream(new ByteArrayInputStream(content), content.length, -1)
                .build();

        try {
            this.minioClient.putObject(args);
            LOG.debug("MinIO 上传: {} 完成, Content-Type: {}", objectName, contentType);
        } catch (Exception e) {
            removeQuietly(objectName, e);
            throw new IllegalStateException(String.format("MinIO upload failed: %s", objectName), e);
        }

        return objectName;
    }

    /// 上传失败时尽力删除可能已经写入的对象。
    ///
    /// @see MinioDisclosureStorage#upload
    private void removeQuietly(String objectName, Exception cause) {
        final RemoveObjectArgs args;
        args = RemoveObjectArgs.builder()
                .bucket(this.properties.bucket)
                .object(objectName)
                .build();

        try {
            this.minioClient.removeObject(args);
        } catch (Exception removeError) {
            cause.addSuppressed(removeError);
        }
    }


    /// @see MinioDisclosureStorage#upload
    private void ensureBucket() {
        if (this.bucketReady) {
            return;
        }

        synchronized (this.monitor) {
            if (this.bucketReady) {
                return;
            }

            try {
                final BucketExistsArgs existsArgs;
                existsArgs = BucketExistsArgs.builder()
                        .bucket(this.properties.bucket)
                        .build();

                if (!this.minioClient.bucketExists(existsArgs)) {
                    final MakeBucketArgs makeArgs;
                    makeArgs = MakeBucketArgs.builder()
                            .bucket(this.properties.bucket)
                            .build();
                    this.minioClient.makeBucket(makeArgs);
                }
                this.bucketReady = true;
            } catch (Exception e) {
                throw new IllegalStateException(String.format("MinIO bucket is unavailable: %s",
                        this.properties.bucket), e);
            }
        } // synchronized
    }

}
