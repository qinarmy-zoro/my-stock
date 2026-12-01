package io.zoro.stock.domain;

/// 股票在市状态。
///
/// <p>对应 `stock.status` 列，以枚举名存储为 varchar。</p>
public enum StockStatus {

    /// 正常交易
    NORMAL,

    /// 已退市
    DELISTED,

    /// 长期停牌
    STOPT,

    /// 未知
    UNKNOWN

}
