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

/// Domain entity representing a **capital party holding relation**.
///
/// <p>Maps to `stock_db.stock_capital_holding` with a unique composite index on
/// `(stock_id, capital_party_id, holding_type, report_date)`. It records *who holds how much*
/// of which stock, while the party itself lives in {@link StockCapitalParty}.</p>
///
/// @see StockCapitalParty
/// @see HoldingType
@Table(name = "stock_capital_holding", catalog = "postgres", schema = "stock_db",
        indexes = {
                @Index(name = "uk_stock_capital_holding", unique = true,
                        fieldList = {"stockId", "capitalPartyId", "holdingType", "reportDate"}),
                @Index(name = "${DEFAULT}", fieldList = "capitalPartyId")
        },
        comment = "资本方持股")
public class StockCapitalHolding extends BaseDomain<StockCapitalHolding> implements FieldAccessPojo {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1767235600000"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "被投资股票 id")
    public long stockId;

    @Column(notNull = true, updatable = false, comment = "资本方 id")
    public long capitalPartyId;

    @Column(notNull = true, precision = 20, comment = "持股关系类型")
    public HoldingType holdingType;

    @Column(comment = "名次")
    public int rankNo;

    @Column(precision = 20, scale = 4, comment = "持股数量")
    public BigDecimal holdShares;

    @Column(precision = 9, scale = 4, comment = "持股比例(%)")
    public BigDecimal holdRatio;

    @Column(precision = 50, comment = "股本性质")
    public String shareNature;

    @Column(notNull = true, updatable = false, defaultValue = "DATE '1970-01-01'", comment = "报告期")
    public LocalDate reportDate;

    @Column(precision = 30, defaultValue = "'SINA'", comment = "数据来源")
    public String source;

}
