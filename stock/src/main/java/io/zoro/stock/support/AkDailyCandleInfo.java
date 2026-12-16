package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.Source;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/// 日线行情的一行数据。
///
/// 支持东方财富 `stock_zh_a_hist_em` 和腾讯 `stock_zh_a_hist_tx`。
/// 列名与类型来自 AKTools 实际响应；数值缺失时保持 `null`。
public class AkDailyCandleInfo {

    /// 股票代码。
    ///
    /// 官方列名：`股票代码`；官方类型：`str`。
    public @Nullable String code;

    /// 数据来源。
    ///
    /// 由请求的行情接口决定：东方财富或腾讯。
    public Source source;

    /// 交易所。
    ///
    /// 不是上游列，由 `code` 按 A 股代码前缀推导。
    public @Nullable Exchange exchange;

    /// 交易日期。
    ///
    /// 官方列名：`日期`；官方类型：日期时间字符串，映射为 `LocalDate`。
    public @Nullable LocalDate date;

    /// 开盘价。
    ///
    /// 官方列名：`开盘`；官方类型：`float`。
    public @Nullable BigDecimal open;

    /// 收盘价。
    ///
    /// 官方列名：`收盘`；官方类型：`float`。
    public @Nullable BigDecimal close;

    /// 最高价。
    ///
    /// 官方列名：`最高`；官方类型：`float`。
    public @Nullable BigDecimal high;

    /// 最低价。
    ///
    /// 官方列名：`最低`；官方类型：`float`。
    public @Nullable BigDecimal low;

    /// 成交量，单位：手。
    ///
    /// 官方列名：`成交量`；官方类型：`int`。
    public @Nullable Long volume;

    /// 成交额，单位：元。
    ///
    /// 官方列名：`成交额`；官方类型：`float`。
    public @Nullable BigDecimal amount;

    /// 振幅，单位：百分比。
    ///
    /// 官方列名：`振幅`；官方类型：`float`。
    public @Nullable BigDecimal amplitude;

    /// 涨跌幅，单位：百分比。
    ///
    /// 官方列名：`涨跌幅`；官方类型：`float`。
    public @Nullable BigDecimal changePct;

    /// 涨跌额。
    ///
    /// 官方列名：`涨跌额`；官方类型：`float`。
    public @Nullable BigDecimal changeAmount;

    /// 换手率，单位：百分比。
    ///
    /// 官方列名：`换手率`；官方类型：`float`。
    public @Nullable BigDecimal turnoverRate;


    public LocalDate getDate() {
        return Objects.requireNonNull(this.date);
    }


}
