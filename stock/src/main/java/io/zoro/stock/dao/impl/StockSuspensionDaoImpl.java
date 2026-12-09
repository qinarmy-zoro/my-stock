package io.zoro.stock.dao.impl;

import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockSuspensionDao;
import org.springframework.stereotype.Repository;

/// Army-backed implementation of {@link StockSuspensionDao}.
@Repository("stockSuspensionDao")
public class StockSuspensionDaoImpl extends ArmyBaseDao implements StockSuspensionDao {

    public StockSuspensionDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

}
