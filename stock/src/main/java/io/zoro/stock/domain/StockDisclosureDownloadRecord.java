package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 公告 PDF 下载失败记录。
///
/// 唯一键为 `(stock_id, url)`，同一下载失败只记录一次。
@Table(name = "stock_disclosure_download_record",
        indexes = {
                @Index(name = "${DEFAULT_VALUE}", unique = true, fieldList = {"stockId", "url", "announcementDate"}),
        },
        comment = "公告下载记录")
public class StockDisclosureDownloadRecord extends BaseDomain<StockDisclosureDownloadRecord> implements StockLog {

    @Generator(value = SNOWFLAKE8,
            params = @Param(name = Snowflake8Generator.START_TIME, value = "1797096681433"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "数据来源")
    public Source source;

    @Column(notNull = true, updatable = false, comment = "股票 id")
    public long stockId;

    @Column(notNull = true, updatable = false, precision = 255, defaultValue = "''", comment = "公告标题")
    public String title;

    @Column(notNull = true, updatable = false, comment = "公告日期")
    public LocalDate announcementDate;

    @Column(notNull = true, updatable = false, precision = 255, comment = "公告链接")
    public String url;

    @Column(precision = 64, comment = "文件 SHA-256")
    public @Nullable String fileHash;

    @Column(precision = 128, comment = "对象存储路径")
    public @Nullable String objectPath;

    @Column(defaultValue = "0", comment = "重试次数")
    public @Nullable Integer retryCount;


    @Override
    public String toString() {
        final StringBuffer sb = new StringBuffer("StockDisclosureDownloadRecord{");
        sb.append("id=").append(id);
        sb.append(", source=").append(source);
        sb.append(", stockId=").append(stockId);
        sb.append(", title='").append(title).append('\'');
        sb.append(", announcementDate=").append(announcementDate);
        sb.append(", url='").append(url).append('\'');
        sb.append(", fileHash='").append(fileHash).append('\'');
        sb.append(", objectPath='").append(objectPath).append('\'');
        sb.append(", retryCount=").append(retryCount);
        sb.append('}');
        return sb.toString();
    }
}
