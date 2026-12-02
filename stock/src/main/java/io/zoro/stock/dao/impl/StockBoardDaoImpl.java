package io.zoro.stock.dao.impl;

import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockBoardDao;
import org.springframework.stereotype.Repository;

/// Army-backed implementation of {@link StockBoardDao}.
@Repository("stockBoardDao")
public class StockBoardDaoImpl extends ArmyBaseDao implements StockBoardDao {

    public StockBoardDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

}
