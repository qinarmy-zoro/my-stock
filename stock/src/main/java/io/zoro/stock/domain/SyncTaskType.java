package io.zoro.stock.domain;

/// 同步任务类型。
///
/// <p>对应 `stock_sync_checkpoint.task_type` 列，一类数据一个任务类型。</p>
public enum SyncTaskType {

    /// 股票列表
    STOCK_LIST,

    /// 板块
    BOARD,

    /// 行业
    INDUSTRY,

    /// 日线行情
    CANDLE,

    /// 公司概况
    COMPANY,

    /// 主营介绍
    BUSINESS,

    /// 主营构成
    SEGMENT,

    /// 资本方持股
    CAPITAL,

    /// 公告元数据
    ANNOUNCEMENT,

    /// 公告 PDF
    PDF,

    /// 字段修复（步骤三：缺失/错映射字段的一次性修复，checkpoint 防重入）
    FIELD_REPAIR

}
