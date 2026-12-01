package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.Generator;
import io.army.annotation.Index;
import io.army.annotation.Param;
import io.army.annotation.Table;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.pojo.FieldAccessPojo;

/// Domain entity representing an **industry** (行业).
///
/// <p>Maps to `stock_db.stock_industry`. Industry is modeled independently from {@link Stock}
/// and {@link StockBoard}, so one industry can cover many stocks without duplicated text columns.</p>
///
/// @see Stock
@Table(name = "stock_industry", catalog = "postgres", schema = "stock_db",
        indexes = {
                @Index(name = "${DEFAULT}", unique = true, fieldList = {"source", "name"})
        },
        comment = "行业")
public class StockIndustry extends BaseDomain<StockIndustry> implements FieldAccessPojo {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1767234600000"))
    @Column
    public long id;

    @Column(notNull = true, precision = 100, comment = "行业名称")
    public String name;

    @Column(precision = 30, defaultValue = "'CNINFO'", comment = "数据来源")
    public String source;

}
