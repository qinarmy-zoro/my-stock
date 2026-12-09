package io.zoro.stock.service;

/// **Step 2 — backfill missing historical data.**
///
/// Runs after step 1. Detects stocks that are missing coverage in any core table
/// (company / candle / business / capital / announcement) and re-runs the per-stock pipeline
/// for only those stocks; phases skip already-stored entities, so only the genuinely missing
/// historical data is fetched.
public interface HistoricalBackfillService extends BaseService {

    /// Execute step 2, appending backfill results to {@code summary}.
    ///
    void run(SyncSummary summary);

}
