package io.zoro.stock.config;

import io.zoro.stock.service.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.UUID;

/// Runs the **three-step startup pipeline** after the application context is ready.
///
/// On startup, in order:
///
/// - {@link IncrementalSyncService} — latest incremental market data (checkpoint-resumable)
/// - {@link HistoricalBackfillService} — backfill missing historical data
/// - {@link FieldRepairService} — repair missing / mis-mapped fields
///
/// The sequence is submitted to the dedicated single-thread sync executor so it never
/// overlaps with a manually triggered {@code POST /api/sync/full}. Steps are idempotent, so an
/// interrupted run resumes from its breakpoints on the next startup.
@Component
public class StockSyncBootstrap implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(StockSyncBootstrap.class);

    private final SyncPipelineService pipeline;

    private final IncrementalSyncService incrementalSyncService;

    private final HistoricalBackfillService historicalBackfillService;

    private final FieldRepairService fieldRepairService;

    /// When `false`, startup skips the three steps; manual endpoints stay available.
    private final boolean autoRun;

    public StockSyncBootstrap(SyncPipelineService pipeline,
                              IncrementalSyncService incrementalSyncService,
                              HistoricalBackfillService historicalBackfillService,
                              FieldRepairService fieldRepairService,
                              @Value("${stock.sync.auto-run:true}") boolean autoRun) {

        this.pipeline = pipeline;
        this.incrementalSyncService = incrementalSyncService;
        this.historicalBackfillService = historicalBackfillService;
        this.fieldRepairService = fieldRepairService;

        this.autoRun = autoRun;

    }

    @Override
    public void run(ApplicationArguments args) {
        if (!this.autoRun) {
            LOG.info("startup sync disabled by stock.sync.auto-run=false");

            return;
        }

        if (this.pipeline.isRunning()) {
            LOG.info("sync already running, skip startup bootstrap");

            return;
        }

        final SyncSummary summary;
        summary = newSummary("BOOTSTRAP");

        summary.running = true;
        summary.startedTime = LocalDateTime.now();
        this.pipeline.publishSummary(summary);

        LOG.info("startup three-step sync queued, taskId={}", summary.taskId);

        this.pipeline.submitSyncTask(() -> execute(summary));
    }

    /// @see StockSyncBootstrap#run
    private void execute(SyncSummary summary) {
        try {
            this.incrementalSyncService.run(summary);
            this.historicalBackfillService.run(summary);
            this.fieldRepairService.run(summary);
            summary.succeeded = summary.total - summary.failed;
            summary.message = "done";

            LOG.info("startup three-step sync finished, total={} succeeded={} failed={}",

                    summary.total, summary.succeeded, summary.failed);
        } catch (Exception e) {
            summary.message = e.getMessage();

            LOG.error("startup three-step sync failed", e);
        } finally {
            summary.running = false;
            summary.finishedTime = LocalDateTime.now();
            this.pipeline.publishSummary(summary);
        }
    }

    /// @see StockSyncBootstrap#run
    private static SyncSummary newSummary(String mode) {
        final SyncSummary summary;
        summary = new SyncSummary();

        summary.taskId = UUID.randomUUID().toString();
        summary.mode = mode;
        return summary;
    }
}
