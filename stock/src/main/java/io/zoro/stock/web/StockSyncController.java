package io.zoro.stock.web;

import io.zoro.stock.domain.StockSyncCheckpoint;
import io.zoro.stock.service.FullSyncVerifier;
import io.zoro.stock.service.StockSyncService;
import io.zoro.stock.service.SyncPipelineService;
import io.zoro.stock.service.SyncSummary;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/// Manual synchronization endpoints.
///
/// | Method | Path                     | Description                          |
/// |--------|--------------------------|--------------------------------------|
/// | POST   | `/api/sync/full`         | Trigger a full-market sync (async)   |
/// | POST   | `/api/sync/stock/{code}` | Sync one stock through the pipeline  |
/// | POST   | `/api/sync/announcements/pdfs` | Retry announcement PDFs only    |
/// | POST   | `/api/sync/announcements/repair` | Announcement-only line (async) |
/// | GET    | `/api/sync/checkpoints`  | List persisted checkpoints           |
/// | GET    | `/api/sync/summary`      | Last (or running) run summary        |
/// | GET    | `/api/sync/verify`       | Full-market completeness check       |
@RestController
@RequestMapping("/api/sync")
public class StockSyncController {

    private final StockSyncService stockSyncService;

    private final SyncPipelineService pipeline;

    private final FullSyncVerifier fullSyncVerifier;

    public StockSyncController(StockSyncService stockSyncService, SyncPipelineService pipeline,
                               FullSyncVerifier fullSyncVerifier) {
        this.stockSyncService = stockSyncService;
        this.pipeline = pipeline;
        this.fullSyncVerifier = fullSyncVerifier;
    }

    @PostMapping("/full")
    public ResponseEntity<Map<String, String>> full() {
        final String taskId;
        taskId = this.stockSyncService.startFullSync();

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("taskId", taskId));
    }

    @PostMapping("/stock/{code}")
    public SyncSummary syncOne(@PathVariable("code") String code) {
        return this.stockSyncService.syncOneStock(code);
    }

    /// Download announcement PDFs only: `PENDING` rows plus `FAILED` rows below the retry cap.
    /// Independent of the announcement list API, so it still works while that upstream is rate-limited.
    @PostMapping("/announcements/pdfs")
    public Map<String, Object> downloadAnnouncementPdfs(
            @RequestParam(value = "batchSize", defaultValue = "200") int batchSize) {
        this.pipeline.downloadPendingPdfs(batchSize);
        return Map.of("batchSize", batchSize, "status", "done");
    }

    /// Announcement-only line: re-fetch the last `days` days of announcements for every stock.
    /// Submitted to the sync executor, so it returns immediately with the task id.
    /// PDFs are not touched; use `/announcements/pdfs` afterwards.
    @PostMapping("/announcements/repair")
    public ResponseEntity<Map<String, String>> repairAnnouncements(
            @RequestParam(value = "days", defaultValue = "2") int days) {
        final String taskId;
        taskId = this.stockSyncService.startAnnouncementRepair(days);

        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(Map.of("taskId", taskId, "days", String.valueOf(days)));
    }

    @GetMapping("/checkpoints")
    public List<StockSyncCheckpoint> checkpoints() {
        return this.stockSyncService.queryCheckpoints();
    }

    @GetMapping("/summary")
    public SyncSummary summary() {
        return this.stockSyncService.lastSummary();
    }

    @GetMapping("/verify")
    public Map<String, Object> verify() {
        return this.fullSyncVerifier.verify();
    }

}
