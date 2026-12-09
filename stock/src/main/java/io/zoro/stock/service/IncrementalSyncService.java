package io.zoro.stock.service;

/// **Step 1 — pull the latest incremental market data.**
///
/// Runs the full market pipeline: stock list → board → company → candle → business →
/// capital → announcement → PDF. Every phase is incremental and idempotent, so an interrupted
/// run resumes from each phase's last checkpoint on the next startup without re-fetching
/// completed work.
public interface IncrementalSyncService extends BaseService {

    /// Execute step 1, appending phase results to {@code summary}.
    ///
    void run(SyncSummary summary);

}
