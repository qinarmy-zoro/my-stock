package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.LocalDate;

/// Domain entity representing **main business composition** by product / region / industry.
///
/// Maps to `stock_db.stock_business_segment` with a unique composite index on
/// `(stock_id, report_date, segment_type, segment_name)`.
/// Source: AKShare `stock_zygc_em`.
///
/// @see SegmentType
/// @see Stock
@Table(name = "stock_business_segment",
        indexes = {
                @Index(name = "${DEFAULT_VALUE}", unique = true,
                        fieldList = {"stockId", "reportDate", "segmentType", "segmentName"})
        },
        comment = "主营构成")
public class StockBusinessSegment extends BaseDomain<StockBusinessSegment> {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1796200969464"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "股票 id")
    public long stockId;

    @Column(notNull = true, updatable = false, comment = "报告期")
    public LocalDate reportDate;

    @Column(notNull = true, precision = 20, comment = "构成类型")
    public SegmentType segmentType;

    @Column(notNull = true, precision = 200, comment = "构成项名称")
    public String segmentName;

    @Column(precision = 20, scale = 2, comment = "主营收入")
    public BigDecimal revenue;

    @Column(precision = 9, scale = 4, comment = "收入比例(%)")
    public BigDecimal revenueRatio;

    @Column(precision = 20, scale = 2, comment = "主营成本")
    public @Nullable BigDecimal cost;

    @Column(precision = 9, scale = 4, comment = "成本比例(%)")
    public @Nullable BigDecimal costRatio;

    @Column(precision = 20, scale = 2, comment = "主营利润")
    public @Nullable BigDecimal profit;

    @Column(precision = 9, scale = 4, comment = "利润比例(%)")
    public @Nullable BigDecimal profitRatio;

    @Column(precision = 9, scale = 4, comment = "毛利率(%)")
    public @Nullable BigDecimal grossMargin;

    @Column(precision = 9, scale = 4, comment = "同比(%)")
    public @Nullable BigDecimal yoy;

    @Column(precision = 30, defaultValue = "'EM'", comment = "数据来源")
    public @Nullable String source;

}
