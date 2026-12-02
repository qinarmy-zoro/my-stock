package io.zoro.stock.dao.impl;

import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockIndustryDao;
import org.springframework.stereotype.Repository;

/// Army-backed implementation of {@link StockIndustryDao}.
@Repository("stockIndustryDao")
public class StockIndustryDaoImpl extends ArmyBaseDao implements StockIndustryDao {

    public StockIndustryDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

}
