package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockSyncCheckpointDao;
import io.zoro.stock.domain.StockSyncCheckpoint;
import io.zoro.stock.domain.StockSyncCheckpoint_;
import io.zoro.stock.domain.SyncTaskType;
import org.springframework.stereotype.Repository;

import java.util.List;

import static io.army.criteria.impl.SQLs.AS;

/// Army-backed implementation of {@link StockSyncCheckpointDao}.
@Repository("stockSyncCheckpointDao")
public class StockSyncCheckpointDaoImpl extends ArmyBaseDao implements StockSyncCheckpointDao {

    public StockSyncCheckpointDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public StockSyncCheckpoint findCheckpoint(SyncTaskType taskType, String targetKey) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockSyncCheckpoint_.T)
                .from(StockSyncCheckpoint_.T, AS, "t")
                .where(StockSyncCheckpoint_.taskType.equal(SQLs::literal, taskType))
                .and(StockSyncCheckpoint_.targetKey.equal(SQLs::literal, targetKey))
                .asQuery();
        return session().queryOne(stmt, StockSyncCheckpoint.class);
    }

    @Override
    public List<StockSyncCheckpoint> queryCheckpoints() {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockSyncCheckpoint_.T)
                .from(StockSyncCheckpoint_.T, AS, "t")
                .asQuery();
        return session().queryObjectList(stmt, StockSyncCheckpoint::new);
    }

    @Override
    public void saveCheckpoint(StockSyncCheckpoint checkpoint) {
        session().save(checkpoint);
    }

    @Override
    public void updateCheckpointField(long id, String fieldName, Object fieldValue) {
        updateField(StockSyncCheckpoint.class, id, fieldName, fieldValue);
    }

}
