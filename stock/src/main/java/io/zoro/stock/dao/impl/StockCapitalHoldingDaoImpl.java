package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.SubQuery;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockCapitalHoldingDao;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockCapitalHolding;
import io.zoro.stock.domain.StockCapitalHolding_;
import io.zoro.stock.domain.Stock_;
import org.springframework.stereotype.Repository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.army.criteria.impl.SQLs.AS;
import static io.army.criteria.impl.SQLs.count;

/// Army-backed implementation of {@link StockCapitalHoldingDao}.
@Repository("stockCapitalHoldingDao")
public class StockCapitalHoldingDaoImpl extends ArmyBaseDao implements StockCapitalHoldingDao {

    public StockCapitalHoldingDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public Set<String> queryHoldingKeys(long stockId) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockCapitalHolding_.T)
                .from(StockCapitalHolding_.T, AS, "t")
                .where(StockCapitalHolding_.stockId.equal(SQLs::literal, stockId))
                .asQuery();
        final List<StockCapitalHolding> list = session().queryObjectList(stmt, StockCapitalHolding::new);
        final Set<String> keys = new HashSet<>(list.size() * 2);
        for (StockCapitalHolding holding : list) {
            keys.add(StockCapitalHoldingDao.holdingKey(holding.capitalPartyId, holding.holdingType, holding.reportDate));
        }
        return keys;
    }

    @Override
    public void saveHoldings(List<StockCapitalHolding> holdings) {
        if (!holdings.isEmpty()) {
            session().batchSave(holdings);
        }
    }

    @Override
    public List<Stock> queryStocksMissing() {
        final Select stmt = SQLs.query()
                .select(Stock_.id, Stock_.exchange, Stock_.code, Stock_.name)
                .from(Stock_.T, AS, "t")
                .where(SQLs.notExists(stockIdSubQuery()))
                .orderBy(Stock_.id)
                .asQuery();
        return session().queryObjectList(stmt, Stock::new);
    }

    @Override
    public long countCoveredStocks() {
        final Select stmt = SQLs.query()
                .select(count(SQLs.DISTINCT, StockCapitalHolding_.stockId).as("cnt"))
                .from(StockCapitalHolding_.T, AS, "t")
                .asQuery();
        return session().queryOne(stmt, Long.class);
    }

    @Override
    public List<String> querySampleMissingStockCodes(int limit) {
        final Select stmt = SQLs.query()
                .select(Stock_.code)
                .from(Stock_.T, AS, "t")
                .where(SQLs.notExists(stockIdSubQuery()))
                .orderBy(Stock_.code)
                .limit(limit)
                .asQuery();
        return session().queryList(stmt, String.class);
    }

    /// Correlated `stock_id` subquery used by coverage checks.
    private static SubQuery stockIdSubQuery() {
        final SubQuery stmt = SQLs.subQuery()
                .select(StockCapitalHolding_.stockId)
                .from(StockCapitalHolding_.T, AS, "x")
                .where(StockCapitalHolding_.stockId.equal(Stock_.id))
                .asQuery();
        return stmt;
    }

}
