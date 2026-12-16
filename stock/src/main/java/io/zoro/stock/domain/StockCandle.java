package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.LocalDate;

/// 不复权日线行情。
///
/// 同一只股票、同一交易日只有一条记录；只保存不复权真实价格。
/// 数据来源可能为东方财富或腾讯。
@Table(name = "stock_candle",
        indexes = {
                @Index(name = "${DEFAULT_VALUE}", unique = true, fieldList = {"stockId", "date"})
        },
        comment = "日线行情")
public class StockCandle extends BaseDomain<StockCandle> {

    @Generator(value = SNOWFLAKE8,
            params = @Param(name = Snowflake8Generator.START_TIME, value = "1796905468477"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "股票 id")
    public long stockId;

    @Column(notNull = true, updatable = false, defaultValue = "300", comment = "数据来源")
    public Source source;

    @Column(notNull = true, updatable = false, comment = "交易日期")
    public LocalDate date;

    @Column(precision = 9, scale = 3, comment = "开盘价")
    public @Nullable BigDecimal open;

    @Column(precision = 9, scale = 3, comment = "收盘价")
    public @Nullable BigDecimal close;

    @Column(precision = 9, scale = 3, comment = "最高价")
    public @Nullable BigDecimal high;

    @Column(precision = 9, scale = 3, comment = "最低价")
    public @Nullable BigDecimal low;

    @Column(comment = "成交量(手)")
    public @Nullable Long volume;

    @Column(precision = 24, scale = 2, comment = "成交额(元)")
    public @Nullable BigDecimal amount;

    @Column(precision = 8, scale = 3, comment = "振幅(%)")
    public @Nullable BigDecimal amplitude;

    @Column(precision = 9, scale = 3, comment = "涨跌幅(%)")
    public @Nullable BigDecimal changePct;

    @Column(precision = 8, scale = 3, comment = "涨跌额")
    public @Nullable BigDecimal changeAmount;

    @Column(precision = 8, scale = 3, comment = "换手率(%)")
    public @Nullable BigDecimal turnoverRate;

}
