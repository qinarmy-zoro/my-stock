package io.zoro.stock.service;

import io.zoro.stock.domain.StockSyncCheckpoint;

import java.util.List;

/// Manual synchronization facade used by the web layer.
public interface StockSyncService extends BaseService {

    /// Start a full-market synchronization asynchronously, returning the task id.
    ///
    String startFullSync();

    /// Start the announcement-only line asynchronously: re-fetch the last `days` days of
    /// announcements for every stock and retry pending/failed PDFs. Returns the task id.
    ///
    String startAnnouncementRepair(int days);

    /// Synchronize one stock synchronously through the complete pipeline.
    ///
    SyncSummary syncOneStock(String code);

    /// Synchronize the stock master data: read all persisted stocks, fetch the latest
    /// exchange lists, and insert only the stocks whose `(exchange, code)` is missing.
    void syncAllStocks();

    /// Last (or currently running) summary, never null.
    ///
    SyncSummary lastSummary();

    /// All persisted sync checkpoints.
    ///
    List<StockSyncCheckpoint> queryCheckpoints();

}
