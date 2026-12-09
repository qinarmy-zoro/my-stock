package io.zoro.stock.domain;

/// Source of a suspension/resumption record.
public enum SuspensionSource {

    /// Eastmoney `stock_tfp_em`.
    EASTMONEY,

    /// Baidu Finance `stock_calendar_suspend_baidu`.
    BAIDU

}
