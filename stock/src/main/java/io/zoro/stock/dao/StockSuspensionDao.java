package io.zoro.stock.dao;

/// DAO for persisted suspension/resumption records.
///
/// Insert via the inherited
/// [BaseDao#batchSaveWithOnConflictIgnore(java.util.List)]: the table's
/// `(source, code, suspendStartDate)` unique index makes re-fetching idempotent.
public interface StockSuspensionDao extends BaseDao {

}
