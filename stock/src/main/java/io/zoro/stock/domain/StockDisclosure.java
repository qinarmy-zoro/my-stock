package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 股票信息披露公告。
///
/// 唯一键为文件内容的 SHA-256 哈希：同一份文件只保留一条记录。
///
/// `(stock_id, announcement_date)` 是普通查询索引，用于按股票和公告日期检索。
@Table(name = "stock_disclosure",
        indexes = {
                @Index(name = "${DEFAULT_VALUE}", unique = true, fieldList = {"stockId", "fileHash", "announcementDate"}),
                @Index(name = "${DEFAULT_VALUE}", fieldList = "url")
        },
        comment = "股票信息披露公告")
public class StockDisclosure extends BaseDomain<StockDisclosure> {

    @Generator(value = SNOWFLAKE8,
            params = @Param(name = Snowflake8Generator.START_TIME, value = "1797080375031"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "数据来源")
    public Source source;

    @Column(notNull = true, updatable = false, precision = 64, comment = "文件 SHA-256")
    public String fileHash;

    @Column(notNull = true, updatable = false, comment = "股票 id")
    public long stockId;

    @Column(notNull = true, updatable = false, precision = 255, comment = "公告标题")
    public String title;

    @Column(notNull = true, updatable = false, comment = "公告日期")
    public LocalDate announcementDate;

    @Column(notNull = true, updatable = false, precision = 255, comment = "公告链接")
    public String url;

    @Column(precision = 128, comment = "对象存储路径")
    @Nullable
    public String objectPath;


}
