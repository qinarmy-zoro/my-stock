package io.zoro.stock.dao;

import io.zoro.stock.domain.StockSyncCheckpoint;
import io.zoro.stock.domain.SyncStatus;
import io.zoro.stock.domain.SyncTaskType;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Integration tests for {@link StockSyncCheckpointDao}.
public class StockSyncCheckpointDaoTests extends AbstractDaoTests {

    @Test
    public void saveCheckpointAndFindCheckpoint(@Autowired StockSyncCheckpointDao dao) {
        final StockSyncCheckpoint checkpoint;
        checkpoint = newCheckpoint();
        dao.saveCheckpoint(checkpoint);
        assertTrue(checkpoint.id > 0L, "saveCheckpoint must generate a Snowflake id");
        final StockSyncCheckpoint found;
        found = dao.findCheckpoint(checkpoint.taskType, checkpoint.targetKey);
        assertNotNull(found, "findCheckpoint must return the inserted checkpoint");
        assertEquals(SyncStatus.PENDING, found.status);
    }

    @Test
    public void findCheckpointMissing(@Autowired StockSyncCheckpointDao dao) {
        final StockSyncCheckpoint missing;
        missing = dao.findCheckpoint(SyncTaskType.CANDLE, "dao-test-missing-" + uniqueCode());
        assertNull(missing, "findCheckpoint must return null for an unknown target key");
    }

    @Test
    public void queryCheckpoints(@Autowired StockSyncCheckpointDao dao) {
        final StockSyncCheckpoint checkpoint;
        checkpoint = newCheckpoint();
        dao.saveCheckpoint(checkpoint);
        final List<StockSyncCheckpoint> checkpoints;
        checkpoints = dao.queryCheckpoints();
        final boolean found;
        found = checkpoints.stream().anyMatch(item -> item.id == checkpoint.id);
        assertTrue(found, "queryCheckpoints must contain the inserted checkpoint");
    }

    @Test
    public void updateCheckpointField(@Autowired StockSyncCheckpointDao dao) {
        final StockSyncCheckpoint checkpoint;
        checkpoint = newCheckpoint();
        dao.saveCheckpoint(checkpoint);
        dao.updateCheckpointField(checkpoint.id, "status", SyncStatus.DONE);
        dao.updateCheckpointField(checkpoint.id, "doneCount", 7L);
        final StockSyncCheckpoint updated;
        updated = dao.findCheckpoint(checkpoint.taskType, checkpoint.targetKey);
        assertNotNull(updated);
        assertEquals(SyncStatus.DONE, updated.status, "status must be updated");
        assertEquals(7L, updated.doneCount, "doneCount must be updated");
    }

    private static StockSyncCheckpoint newCheckpoint() {
        final StockSyncCheckpoint checkpoint;
        checkpoint = new StockSyncCheckpoint();
        checkpoint.taskType = SyncTaskType.CANDLE;
        checkpoint.targetKey = "dao-test-" + uniqueCode();
        checkpoint.status = SyncStatus.PENDING;
        checkpoint.totalCount = 10L;
        checkpoint.doneCount = 0L;
        return checkpoint;
    }

}
