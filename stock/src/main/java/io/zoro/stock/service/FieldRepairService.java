package io.zoro.stock.service;

/// **Step 3 — detect and repair missing or mis-mapped fields.**
///
/// <p>Runs after steps 1 and 2. Combines:</p>
/// <ul>
///   <li>One-time mapping corrections (guarded by a {@code FIELD_REPAIR} checkpoint so they never
///       run twice): convert historically stored Tencent turnover ratios to percentages, and
///       re-pull business segments whose category was misread before the {@code 分类类型} fix.</li>
///   <li>Recurring gap detection (every startup): null derived candle fields and null company key
///       fields. Affected rows are deleted (candle columns are {@code updatable = false}) and
///       re-pulled with the provider-correct field mapping.</li>
/// </ul>
public interface FieldRepairService extends BaseService {

    /// Execute step 3, appending repair results to {@code summary}.
    void run(SyncSummary summary);

}
