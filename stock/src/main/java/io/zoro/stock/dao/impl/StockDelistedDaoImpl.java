package io.zoro.stock.dao.impl;

import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockDelistedDao;
import org.springframework.stereotype.Repository;

/// 基于 Army 实现的 {@link StockDelistedDao}。
@Repository("stockDelistedDao")
public class StockDelistedDaoImpl extends ArmyBaseDao implements StockDelistedDao {

    public StockDelistedDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

}
