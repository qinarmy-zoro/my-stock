package io.zoro.stock.domain;

/// 主营构成分类。
///
/// <p>对应 `stock_business_segment.segment_type` 列。</p>
public enum SegmentType {

    /// 按产品
    PRODUCT,

    /// 按地区
    REGION,

    /// 按行业
    INDUSTRY

}
