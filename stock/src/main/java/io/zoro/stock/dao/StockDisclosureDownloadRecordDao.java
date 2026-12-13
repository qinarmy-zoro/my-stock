package io.zoro.stock.dao;

import io.zoro.stock.domain.StockDisclosureDownloadRecord;

import java.time.LocalDate;

/// 公告下载记录 DAO。
public interface StockDisclosureDownloadRecordDao extends BaseDao {

    /// 更新下载记录的 fileHash 和 objectPath。
    ///
    /// @return 受影响行数
    long updateDownStatus(StockDisclosureDownloadRecord record);

    boolean isCompleted(long stockId, String url, LocalDate announcementDate);

}
