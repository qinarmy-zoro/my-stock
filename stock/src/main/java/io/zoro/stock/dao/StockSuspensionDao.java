package io.zoro.stock.dao;

import io.zoro.stock.domain.StockSuspension;

import java.time.LocalDate;
import java.util.List;

/// DAO for persisted suspension/resumption records.
///
/// The entity carries transient `code` / `exchange` fields; this DAO resolves
/// `stock_id` with a scalar subquery while inserting, so callers do not need to
/// query the stock table first.
public interface StockSuspensionDao extends BaseDao {

    /// Insert suspension records, resolving `stock_id` from `(exchange, code)`
    /// with a subquery and skipping duplicate unique keys.
    ///
    /// @param list records carrying transient `code` / `exchange`
    void batchSaveWithStockIdSubQuery(List<StockSuspension> list);

    /// Stock ids that are still suspended on `date` (no resume, or resume/end in the future).
    List<Long> queryActiveStockIds(LocalDate date);

}
