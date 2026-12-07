package io.zoro.stock.dao;

import io.zoro.stock.domain.StockSyncCheckpoint;
import io.zoro.stock.domain.SyncTaskType;
import org.jspecify.annotations.Nullable;

/// Persistence operations on the `stock_sync_checkpoint` table.
public interface StockSyncCheckpointDao extends BaseDao {

    @Nullable StockSyncCheckpoint findCheckpoint(SyncTaskType taskType, String targetKey);

    void updateCheckpointField(long id, String fieldName, Object fieldValue);

}
