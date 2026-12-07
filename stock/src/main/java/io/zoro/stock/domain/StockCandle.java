package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.LocalDate;

/// Domain entity representing **daily K-line candles**.
///
/// Maps to `stock_db.stock_candle` with a unique composite index on
/// `(stock_id, trade_date)`; one stock has exactly one daily candle per trading day.
///
/// All price columns use `NUMERIC(12,3)` to keep the same precision as the upstream
/// AKShare payload, and volume/amount keep `NUMERIC(20,2)` to avoid cent-level truncation.
///
/// @see AdjustType
/// @see Stock
@Table(name = "stock_candle",
        indexes = {
                @Index(name = "${DEFAULT_VALUE}", unique = true, fieldList = {"stockId", "tradeDate"})
        },
        comment = "股票日线")
public class StockCandle extends BaseDomain<StockCandle> {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1796200964441"))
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
    public @Nullable BigDecimal low;

    @Column(precision = 12, scale = 3, updatable = false, comment = "收盘价")
    public @Nullable BigDecimal close;

    @Column(precision = 12, scale = 3, updatable = false, comment = "昨收价")
    public @Nullable BigDecimal prevClose;

    @Column(precision = 20, scale = 2, updatable = false, comment = "成交量(手)")
    public @Nullable BigDecimal volume;

    @Column(precision = 20, scale = 2, updatable = false, comment = "成交额(元)")
    public @Nullable BigDecimal amount;

    @Column(precision = 9, scale = 3, updatable = false, comment = "振幅(%)")
    public @Nullable BigDecimal amplitude;

    @Column(precision = 9, scale = 3, updatable = false, comment = "涨跌幅(%)")
    public @Nullable BigDecimal chgPct;

    @Column(precision = 12, scale = 3, updatable = false, comment = "涨跌额")
    public @Nullable BigDecimal changeAmount;

    @Column(precision = 9, scale = 3, comment = "换手率(%)")
    public @Nullable BigDecimal turnoverRate;

}
