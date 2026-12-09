package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.mapping.TextType;
import org.jspecify.annotations.Nullable;

/// Domain entity representing a **main business introduction** (one row per stock).
///
/// Maps to `stock_db.stock_business` with a unique index on `stock_id`.
/// Source: AKShare `stock_zyjs_ths`.
///
/// @see Stock
/// @see StockBusinessSegment
@Table(name = "stock_business",
        indexes = @Index(name = "${DEFAULT_VALUE}", unique = true, fieldList = "stockId"),
        comment = "主营介绍")
public class StockBusiness extends BaseDomain<StockBusiness> {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1796825407291"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "股票 id")
    public long stockId;

    @Mapping(type = TextType.class)
    @Column(comment = "主营业务")
    public String mainBusiness;

    @Mapping(type = TextType.class)
    @Column(comment = "产品类型")
    public String productType;

    @Mapping(type = TextType.class)
    @Column(comment = "产品名称")
    public @Nullable String productName;

    @Mapping(type = TextType.class)
    @Column(comment = "经营范围")
    public @Nullable String businessScope;

    @Column(precision = 30, defaultValue = "'THS'", comment = "数据来源")
    public @Nullable String source;
}
