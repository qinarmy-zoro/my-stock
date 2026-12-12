package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;

import java.time.LocalDate;

/// 单只股票的公告拉取日志。
///
/// 唯一键为 `(stock_id, date)`：同一只股票同一天只拉取一次。
@Table(name = "stock_disclosure_pull_log",
        indexes = @Index(name = "${DEFAULT_VALUE}", unique = true, fieldList = {"stockId", "date"}),
        immutable = true,
        comment = "公告拉取日志"
)

public class StockDisclosurePullLog extends MinBaseDomain<StockDisclosurePullLog> {

    @Generator(value = SNOWFLAKE8,
            params = @Param(name = Snowflake8Generator.START_TIME, value = "1797087395183"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "股票 id")
    public long stockId;

    @Column(notNull = true, updatable = false, comment = "拉取日期")
    public LocalDate date;

}
