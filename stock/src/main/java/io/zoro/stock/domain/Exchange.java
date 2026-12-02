package io.zoro.stock.domain;

/// 证券交易所。
///
/// <p>对应 `stock.exchange` / `stock_board.exchange` 列，以枚举名存储为 varchar。</p>
public enum Exchange {

    /// 上海证券交易所
    SH,

    /// 深圳证券交易所
    SZ,

    /// 北京证券交易所
    BJ

}
