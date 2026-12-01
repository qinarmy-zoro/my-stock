package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.Generator;
import io.army.annotation.Index;
import io.army.annotation.Param;
import io.army.annotation.Table;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.pojo.FieldAccessPojo;

import java.math.BigDecimal;
import java.time.LocalDate;

/// Domain entity representing **main business composition** by product / region / industry.
///
/// <p>Maps to `stock_db.stock_business_segment` with a unique composite index on
/// `(stock_id, report_date, segment_type, segment_name)`.
/// Source: AKShare `stock_zygc_em`.</p>
///
/// @see SegmentType
/// @see Stock
@Table(name = "stock_business_segment", catalog = "postgres", schema = "stock_db",
        indexes = {
                @Index(name = "uk_stock_business_segment", unique = true,
                        fieldList = {"stockId", "reportDate", "segmentType", "segmentName"})
        },
        comment = "主营构成")
public class StockBusinessSegment extends BaseDomain<StockBusinessSegment> implements FieldAccessPojo {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1767229600000"))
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
    public BigDecimal cost;

    @Column(precision = 9, scale = 4, comment = "成本比例(%)")
    public BigDecimal costRatio;

    @Column(precision = 20, scale = 2, comment = "主营利润")
    public BigDecimal profit;

    @Column(precision = 9, scale = 4, comment = "利润比例(%)")
    public BigDecimal profitRatio;

    @Column(precision = 9, scale = 4, comment = "毛利率(%)")
    public BigDecimal grossMargin;

    @Column(precision = 9, scale = 4, comment = "同比(%)")
    public BigDecimal yoy;

    @Column(precision = 30, defaultValue = "'EM'", comment = "数据来源")
    public String source;

}
