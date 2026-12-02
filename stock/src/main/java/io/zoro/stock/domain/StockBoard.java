package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.pojo.FieldAccessPojo;

/// Domain entity representing a **listing board** (板块).
///
/// <p>Maps to `stock_db.stock_board`. A board is the trading venue segment of an exchange,
/// for example 沪市主板 / 科创板 / 深市主板 / 创业板 / 北交所.</p>
///
/// <p>It is modeled separately instead of being a plain text column on {@link Stock}, so that
/// board-level statistics can be done by `board_id`.</p>
///
/// @see Stock
@Table(name = "stock_board",
        indexes = {
                @Index(name = "${DEFAULT_VALUE}", unique = true, fieldList = {"exchange", "code"})
        },
        comment = "板块")
public class StockBoard extends BaseDomain<StockBoard> implements FieldAccessPojo {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1796200967454"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, precision = 10, comment = "交易所代码")
    public String exchange;

    @Column(notNull = true, updatable = false, precision = 30, comment = "板块代码")
    public String code;

    @Column(notNull = true, precision = 100, comment = "板块名称")
    public String name;

    @Column(precision = 30, defaultValue = "'LOCAL'", comment = "数据来源")
    public String source;

}
