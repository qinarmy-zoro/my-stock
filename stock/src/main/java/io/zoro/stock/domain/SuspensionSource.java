package io.zoro.stock.domain;

/// 停复牌记录的数据来源。
public enum SuspensionSource {

    /// 东方财富 `stock_tfp_em`。
    EASTMONEY,

    /// 百度股市通 `stock_calendar_suspend_baidu`。
    BAIDU

}
