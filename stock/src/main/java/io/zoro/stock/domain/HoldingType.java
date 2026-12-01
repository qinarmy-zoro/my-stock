package io.zoro.stock.domain;

/// 持股关系类型。
///
/// <p>对应 `stock_capital_holding.holding_type` 列。</p>
public enum HoldingType {

    /// 十大股东
    TOP10,

    /// 十大流通股东
    TOP10_FLOAT,

    /// 实际控制人
    CONTROLLER,

    /// 机构持股
    INSTITUTION

}
