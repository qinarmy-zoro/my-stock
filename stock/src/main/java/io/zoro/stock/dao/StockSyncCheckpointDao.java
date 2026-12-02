package io.zoro.stock.dao;

import io.zoro.stock.domain.StockSyncCheckpoint;
import io.zoro.stock.domain.SyncTaskType;

import java.util.List;

/// Persistence operations on the `stock_sync_checkpoint` table.
public interface StockSyncCheckpointDao extends BaseDao {

    StockSyncCheckpoint findCheckpoint(SyncTaskType taskType, String targetKey);

    List<StockSyncCheckpoint> queryCheckpoints();

    void saveCheckpoint(StockSyncCheckpoint checkpoint);

    void updateCheckpointField(long id, String fieldName, Object fieldValue);

}
