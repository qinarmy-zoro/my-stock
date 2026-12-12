package io.zoro.stock.service;

import io.zoro.stock.domain.StockDisclosureDownloadRecord;

/// 公告下载记录服务。
public interface StockDisclosureDownloadRecordService extends BaseService {

    /// 更新下载记录的 fileHash 和 objectPath。
    ///
    /// @return 受影响行数
    long safeUpdateDownStatus(StockDisclosureDownloadRecord record);

}
