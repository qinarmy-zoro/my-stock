package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.Generator;
import io.army.annotation.Index;
import io.army.annotation.Param;
import io.army.annotation.Table;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.pojo.FieldAccessPojo;

import java.time.LocalDateTime;

/// Domain entity representing **announcement PDF metadata**.
///
/// <p>Maps to `stock_db.stock_announcement`. The PDF binary itself lives in MinIO (bucket `stock`),
/// this table only keeps the metadata and storage locator.</p>
///
/// ### Idempotency
/// `announcement_key` is a SHA-256 over `stock_id + publish_time + title`, and is unique.
/// `object_key` is unique as well, so re-running the synchronizer never stores the same
/// PDF twice.
///
/// ### Publish Time
/// `publish_time` is stored as `TIMESTAMP` and keeps minute precision when the upstream
/// payload provides it; when only a date is available it is normalized to `00:00`.
///
/// @see AnnouncementStatus
@Table(name = "stock_announcement", catalog = "postgres", schema = "stock_db",
        indexes = {
                @Index(name = "${DEFAULT}", unique = true, fieldList = "announcementKey"),
                @Index(name = "${DEFAULT}", unique = true, fieldList = "objectKey"),
                @Index(name = "${DEFAULT}", fieldList = {"stockId", "publishTime"}),
                @Index(name = "${DEFAULT}", fieldList = "publishTime")
        },
        comment = "公告 PDF 元数据")
public class StockAnnouncement extends BaseDomain<StockAnnouncement> implements FieldAccessPojo {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1767231600000"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "股票 id")
    public long stockId;

    @Column(notNull = true, updatable = false, precision = 500, comment = "公告标题")
    public String title;

    @Column(precision = 100, comment = "公告类型")
    public String noticeType;

    @Column(notNull = true, updatable = false, comment = "公告发布时间")
    public LocalDateTime publishTime;

    @Column(notNull = true, updatable = false, precision = 64, comment = "幂等键")
    public String announcementKey;

    @Column(precision = 30, defaultValue = "'CNINFO'", comment = "数据来源")
    public String source;

    @Column(precision = 1000, comment = "详情页地址")
    public String sourceUrl;

    @Column(precision = 1000, comment = "PDF 直链")
    public String pdfUrl;

    @Column(precision = 63, defaultValue = "'stock'", comment = "MinIO 桶")
    public String bucket;

    @Column(precision = 500, comment = "MinIO 对象键")
    public String objectKey;

    @Column(precision = 100, comment = "对象 ETag")
    public String etag;

    @Column(comment = "文件字节数")
    public long fileSize;

    @Column(precision = 64, comment = "文件 SHA-256")
    public String sha256;

    @Column(notNull = true, precision = 20, defaultValue = "'PENDING'", comment = "下载状态")
    public AnnouncementStatus downloadStatus;

    @Column(defaultValue = "0", comment = "重试次数")
    public int retryCount;

    @Column(precision = 1000, comment = "失败原因")
    public String failReason;

}
