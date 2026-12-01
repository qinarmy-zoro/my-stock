package io.zoro.stock.web;

import io.zoro.stock.domain.StockSyncCheckpoint;
import io.zoro.stock.service.StockSyncService;
import io.zoro.stock.service.SyncSummary;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/// Manual synchronization endpoints.
///
/// | Method | Path                     | Description                          |
/// |--------|--------------------------|--------------------------------------|
/// | POST   | `/api/sync/full`         | Trigger a full-market sync (async)   |
/// | POST   | `/api/sync/stock/{code}` | Sync one stock through the pipeline  |
/// | GET    | `/api/sync/checkpoints`  | List persisted checkpoints           |
/// | GET    | `/api/sync/summary`      | Last (or running) run summary        |
@RestController
@RequestMapping("/api/sync")
public class StockSyncController {

    private final StockSyncService stockSyncService;

    public StockSyncController(StockSyncService stockSyncService) {
        this.stockSyncService = stockSyncService;
    }

    @PostMapping("/full")
    public ResponseEntity<Map<String, String>> full() {
        final String taskId = this.stockSyncService.startFullSync();
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("taskId", taskId));
    }

    @PostMapping("/stock/{code}")
    public SyncSummary syncOne(@PathVariable("code") String code) {
        return this.stockSyncService.syncOneStock(code);
    }

    @GetMapping("/checkpoints")
    public List<StockSyncCheckpoint> checkpoints() {
        return this.stockSyncService.queryCheckpoints();
    }

    @GetMapping("/summary")
    public SyncSummary summary() {
        return this.stockSyncService.lastSummary();
    }

}
