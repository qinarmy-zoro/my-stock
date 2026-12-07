package io.zoro.stock.service;

import org.jspecify.annotations.Nullable;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/// Mutable summary of a synchronization run.
///
/// Exposed through the REST endpoint `/api/sync/summary`. Public fields follow the module
/// style, no getter/setter.
public class SyncSummary {

    public @Nullable String taskId;

    public @Nullable String mode;

    public @Nullable LocalDateTime startedTime;

    public @Nullable LocalDateTime finishedTime;

    public long total;

    public long succeeded;

    public long failed;

    public boolean running;

    public @Nullable String message;

    public final List<String> failedCodes = new ArrayList<>();

    public final Map<String, Long> tableCounts = new LinkedHashMap<>();

}
