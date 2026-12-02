package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockIndustryDao;
import io.zoro.stock.domain.StockIndustry;
import io.zoro.stock.domain.StockIndustry_;
import org.springframework.stereotype.Repository;

import java.util.List;

import static io.army.criteria.impl.SQLs.AS;

/// Army-backed implementation of {@link StockIndustryDao}.
@Repository("stockIndustryDao")
public class StockIndustryDaoImpl extends ArmyBaseDao implements StockIndustryDao {

    public StockIndustryDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public List<StockIndustry> queryAllIndustries() {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockIndustry_.T)
                .from(StockIndustry_.T, AS, "t")
                .asQuery();
        return session().queryObjectList(stmt, StockIndustry::new);
    }

    @Override
    public void saveIndustry(StockIndustry industry) {
        session().save(industry);
    }

}
