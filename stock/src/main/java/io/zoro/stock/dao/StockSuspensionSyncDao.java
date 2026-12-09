package io.zoro.stock.dao;

import io.zoro.stock.domain.StockSuspensionSync;
import org.jspecify.annotations.Nullable;

/// DAO for the suspension/resumption sync-date table.
public interface StockSuspensionSyncDao extends BaseDao {

    /// Latest successfully synchronized date, or `null` when no date has completed.
    @Nullable StockSuspensionSync findLatest();

}
