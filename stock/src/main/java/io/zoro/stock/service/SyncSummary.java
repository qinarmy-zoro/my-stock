package io.zoro.stock.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/// Mutable summary of a synchronization run.
///
/// <p>Exposed through the REST endpoint `/api/sync/summary`. Public fields follow the module
/// style, no getter/setter.</p>
public class SyncSummary {

    public String taskId;

    public String mode;

    public LocalDateTime startedTime;

    public LocalDateTime finishedTime;

    public long total;

    public long succeeded;

    public long failed;

    public boolean running;

    public String message;

    public final List<String> failedCodes = new ArrayList<>();

    public final Map<String, Long> tableCounts = new LinkedHashMap<>();

}
