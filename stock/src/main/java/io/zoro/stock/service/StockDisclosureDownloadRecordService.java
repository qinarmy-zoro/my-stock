package io.zoro.stock.service;

import io.zoro.stock.domain.StockDisclosureDownloadRecord;

import java.time.LocalDate;

/// 公告下载记录服务。
public interface StockDisclosureDownloadRecordService extends BaseService {

    /// 更新下载记录的 fileHash 和 objectPath。
    ///
    /// @return 受影响行数
    long updateDownStatusIndependent(StockDisclosureDownloadRecord record);

    boolean isCompleted(long stockId, String url, LocalDate announcementDate);

}
