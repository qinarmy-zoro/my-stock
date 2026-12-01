package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.Generator;
import io.army.annotation.Index;
import io.army.annotation.Param;
import io.army.annotation.Table;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.pojo.FieldAccessPojo;

/// Domain entity representing a **main business introduction** (one row per stock).
///
/// <p>Maps to `stock_db.stock_business` with a unique index on `stock_id`.
/// Source: AKShare `stock_zyjs_ths`.</p>
///
/// @see Stock
/// @see StockBusinessSegment
@Table(name = "stock_business", catalog = "postgres", schema = "stock_db",
        indexes = @Index(name = "${DEFAULT}", unique = true, fieldList = "stockId"),
        comment = "主营介绍")
public class StockBusiness extends BaseDomain<StockBusiness> implements FieldAccessPojo {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1767228600000"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "股票 id")
    public long stockId;

    @Column(comment = "主营业务")
    public String mainBusiness;

    @Column(precision = 1000, comment = "产品类型")
    public String productType;

    @Column(precision = 1000, comment = "产品名称")
    public String productName;

    @Column(comment = "经营范围")
    public String businessScope;

    @Column(precision = 30, defaultValue = "'THS'", comment = "数据来源")
    public String source;

}
