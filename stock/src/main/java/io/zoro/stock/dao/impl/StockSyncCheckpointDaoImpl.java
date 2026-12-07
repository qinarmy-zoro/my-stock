package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockSyncCheckpointDao;
import io.zoro.stock.domain.StockSyncCheckpoint;
import io.zoro.stock.domain.StockSyncCheckpoint_;
import io.zoro.stock.domain.SyncTaskType;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import static io.army.criteria.impl.SQLs.AS;

/// Army-backed implementation of {@link StockSyncCheckpointDao}.
@Repository("stockSyncCheckpointDao")
public class StockSyncCheckpointDaoImpl extends ArmyBaseDao implements StockSyncCheckpointDao {

    public StockSyncCheckpointDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public @Nullable StockSyncCheckpoint findCheckpoint(SyncTaskType taskType, String targetKey) {
        final Select stmt;
        stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockSyncCheckpoint_.T)
                .from(StockSyncCheckpoint_.T, AS, "t")
                .where(StockSyncCheckpoint_.taskType.equal(SQLs::literal, taskType))
                .and(StockSyncCheckpoint_.targetKey.equal(SQLs::literal, targetKey))
                .asQuery();

        return session().queryOne(stmt, StockSyncCheckpoint.class);
    }

    @Override
    public void updateCheckpointField(long id, String fieldName, Object fieldValue) {
        updateField(StockSyncCheckpoint.class, id, fieldName, fieldValue);
    }

}
