package io.zoro.stock.dao.impl;

import io.army.criteria.LiteralMode;
import io.army.dao.ArmySyncBaseDao;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.BaseDao;

/// Base DAO implementation that injects the Army `SyncSessionContext`.
///
/// <p>All concrete DAOs extend this class to inherit generic CRUD helpers such as
/// `save`, `batchSave`, `getByUnique` and `rowCount`.</p>
public class ArmyBaseDao extends ArmySyncBaseDao implements BaseDao {

    protected ArmyBaseDao(SyncSessionContext sessionContext) {
        super(sessionContext);
    }


    @Override
    protected final LiteralMode batchSaveLiteralMode() {
        return LiteralMode.PREFERENCE;
    }


}
