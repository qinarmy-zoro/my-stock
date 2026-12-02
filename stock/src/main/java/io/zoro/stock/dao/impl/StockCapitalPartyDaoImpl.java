package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockCapitalPartyDao;
import io.zoro.stock.domain.StockCapitalParty;
import io.zoro.stock.domain.StockCapitalParty_;
import org.springframework.stereotype.Repository;

import java.util.List;

import static io.army.criteria.impl.SQLs.AS;

/// Army-backed implementation of {@link StockCapitalPartyDao}.
@Repository("stockCapitalPartyDao")
public class StockCapitalPartyDaoImpl extends ArmyBaseDao implements StockCapitalPartyDao {

    public StockCapitalPartyDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public StockCapitalParty findCapitalParty(String name) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockCapitalParty_.T)
                .from(StockCapitalParty_.T, AS, "t")
                .where(StockCapitalParty_.name.equal(SQLs::literal, name))
                .asQuery();
        return session().queryOne(stmt, StockCapitalParty.class);
    }

    @Override
    public List<StockCapitalParty> queryAllCapitalParties() {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockCapitalParty_.T)
                .from(StockCapitalParty_.T, AS, "t")
                .asQuery();
        return session().queryObjectList(stmt, StockCapitalParty::new);
    }

    @Override
    public void saveCapitalParty(StockCapitalParty party) {
        session().save(party);
    }

}
