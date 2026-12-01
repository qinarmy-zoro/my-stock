package io.zoro.stock.domain;

/// 同步任务状态。
///
/// <p>对应 `stock_sync_checkpoint.status` 列。</p>
public enum SyncStatus {

    /// 待执行
    PENDING,

    /// 执行中
    RUNNING,

    /// 已完成
    DONE,

    /// 失败，等待重试
    FAILED,

    /// 无需执行
    SKIPPED

}
