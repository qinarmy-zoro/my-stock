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

/// Domain entity representing **daily K-line candles**.
///
/// <p>Maps to `stock_db.stock_candle` with a unique composite index on
/// `(stock_id, adjust_type, trade_date)`.</p>
///
/// <p>All price columns use `NUMERIC(12,3)` to keep the same precision as the upstream
/// AKShare payload, and volume/amount keep `NUMERIC(20,2)` to avoid cent-level truncation.</p>
///
/// @see AdjustType
/// @see Stock
@Table(name = "stock_candle", catalog = "postgres", schema = "stock_db",
        indexes = {
                @Index(name = "${DEFAULT}", unique = true, fieldList = {"stockId", "adjustType", "tradeDate"}),
                @Index(name = "${DEFAULT}", fieldList = "tradeDate")
        },
        comment = "股票日线")
public class StockCandle extends BaseDomain<StockCandle> implements FieldAccessPojo {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1767226600000"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "股票 id")
    public long stockId;

    @Column(notNull = true, updatable = false, comment = "交易日")
    public LocalDate tradeDate;

    @Column(notNull = true, precision = 10, defaultValue = "'QFQ'", comment = "复权类型")
    public AdjustType adjustType;

    @Column(precision = 12, scale = 3, updatable = false, comment = "开盘价")
    public BigDecimal open;

    @Column(precision = 12, scale = 3, updatable = false, comment = "最高价")
    public BigDecimal high;

    @Column(precision = 12, scale = 3, updatable = false, comment = "最低价")
    public BigDecimal low;

    @Column(precision = 12, scale = 3, updatable = false, comment = "收盘价")
    public BigDecimal close;

    @Column(precision = 12, scale = 3, updatable = false, comment = "昨收价")
    public BigDecimal prevClose;

    @Column(precision = 20, scale = 2, updatable = false, comment = "成交量(手)")
    public BigDecimal volume;

    @Column(precision = 20, scale = 2, updatable = false, comment = "成交额(元)")
    public BigDecimal amount;

    @Column(precision = 9, scale = 3, updatable = false, comment = "振幅(%)")
    public BigDecimal amplitude;

    @Column(precision = 9, scale = 3, updatable = false, comment = "涨跌幅(%)")
    public BigDecimal chgPct;

    @Column(precision = 12, scale = 3, updatable = false, comment = "涨跌额")
    public BigDecimal changeAmount;

    @Column(precision = 9, scale = 3, updatable = false, comment = "换手率(%)")
    public BigDecimal turnoverRate;

}
