package io.zoro.stock.service;

/// Service for pulling and persisting suspension/resumption records.
public interface StockSuspensionService extends BaseService {

    /// Fetch today's suspension/resumption data from both AKTools sources and persist it.
    ///
    /// Duplicate `(source, code, suspendStartDate)` records are skipped by the
    /// table's unique index and `batchSaveWithOnConflictIgnore`.
    void sync();

}
