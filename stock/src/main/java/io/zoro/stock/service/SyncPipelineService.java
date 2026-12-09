package io.zoro.stock.service;

import io.zoro.stock.domain.Stock;

import java.util.List;

/// Orchestration surface reused by the **three startup steps**
/// ({@link IncrementalSyncService}, {@link HistoricalBackfillService}, {@link FieldRepairService}).
///
/// Each method maps to one (or a sequence of) idempotent phase already implemented in
/// {@code StockSyncServiceImpl}; exposing them here keeps the three steps in separate classes
/// without duplicating the phase logic.
///
/// ### Idempotency / checkpoint resume
/// Every phase loads existing unique keys before inserting and resumes from the last stored
/// boundary (for example {@code maxCandleDate + 1}), so a run interrupted halfway continues on
/// the next startup without re-fetching completed work.
public interface SyncPipelineService extends BaseService {

    /// Whether a sync run is currently in progress (drives the startup guard).
    ///
    boolean isRunning();

    /// All stocks currently stored — the working set for every phase.
    ///
    List<Stock> allStocks();

    /// Fetch the latest market stock list and rebuild boards (idempotent upsert).
    ///
    void syncMarketListAndBoard(SyncSummary summary);

    /// Run the per-stock phases in order: company → ipo → candle → business → capital → announcement.
    ///
    void runPerStockPhases(List<Stock> stocks, SyncSummary summary);

    /// Company profile + industry phase only.
    ///
    void runCompanyPhase(List<Stock> stocks, SyncSummary summary);

    /// IPO issue price phase only.
    ///
    void runIpoPhase(List<Stock> stocks, SyncSummary summary);

    /// Daily candle phase only.
    ///
    void runCandlePhase(List<Stock> stocks, SyncSummary summary);

    /// Main business + segment phase only.
    ///
    void runBusinessPhase(List<Stock> stocks, SyncSummary summary);

    /// Download pending announcement PDFs into MinIO until none remain.
    ///
    void downloadPendingPdfs(int batchSize);

    /// Re-fetch the last `days` days of announcements for every stock and retry failed PDFs.
    ///
    void repairRecentAnnouncements(int days);

    /// Publish a run summary as the current/latest one (visible via {@code /api/sync/summary}).
    ///
    void publishSummary(SyncSummary summary);

    /// Submit a task to the dedicated single-thread sync executor, serializing startup and manual runs.
    ///
    void submitSyncTask(Runnable task);

}
