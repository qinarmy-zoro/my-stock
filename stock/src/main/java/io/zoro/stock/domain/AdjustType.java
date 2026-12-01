package io.zoro.stock.domain;

/// K 线复权类型。
///
/// <p>对应 `stock_candle.adjust_type` 列，用于区分同一交易日不同复权口径的行情。</p>
public enum AdjustType {

    /// 不复权
    NONE,

    /// 前复权
    QFQ,

    /// 后复权
    HFQ

}
