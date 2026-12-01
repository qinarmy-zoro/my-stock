package io.zoro.stock.domain;

/// 公告 PDF 存储状态。
///
/// <p>对应 `stock_announcement.download_status` 列，驱动元数据落库与 MinIO 上传两阶段的幂等重试。</p>
public enum AnnouncementStatus {

    /// 待下载
    PENDING,

    /// 下载中
    DOWNLOADING,

    /// 已入 MinIO
    DONE,

    /// 下载失败，等待重试
    FAILED,

    /// 内容重复，未重复存储
    DUPLICATE

}
