package io.zoro.stock.service;

/// Service for pulling and persisting suspension/resumption records.
public interface StockSuspensionService extends BaseService {

    /// Sync suspension/resumption data from the latest recorded date through the latest
    /// completed trading day.
    ///
    /// Today is included only after 20:00 (market close plus five hours). When no sync
    /// date exists yet, the run starts from 2010-01-01 to backfill history. Rows whose
    /// exchange is not present in the `stock` table are skipped. Each attempted date is
    /// recorded in the immutable `stock_suspension_sync` log only after success.
    void syncTodaySuspensions();

}
