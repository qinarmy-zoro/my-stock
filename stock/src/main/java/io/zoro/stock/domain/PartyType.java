package io.zoro.stock.domain;

/// 资本方主体类型。
///
/// <p>对应 `stock_capital_party.party_type` 列。当类型为 {@link #LISTED_STOCK} 时，
/// 该资本方自身也是上市公司，`stock_capital_party.stock_id` 必须回填。</p>
public enum PartyType {

    /// 自然人
    NATURAL_PERSON,

    /// 机构（非上市公司）
    INSTITUTION,

    /// 上市公司
    LISTED_STOCK,

    /// 其他
    OTHER

}
