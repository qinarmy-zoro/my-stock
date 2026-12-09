package io.zoro.stock.dao.impl;

import io.army.criteria.Delete;
import io.army.criteria.Select;
import io.army.criteria.SubQuery;
import io.army.criteria.impl.Postgres;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockBusinessDao;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockBusiness;
import io.zoro.stock.domain.StockBusiness_;
import io.zoro.stock.domain.Stock_;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.util.List;

import static io.army.criteria.impl.SQLs.AS;
import static io.army.criteria.impl.SQLs.count;

/// Army-backed implementation of {@link StockBusinessDao}.
@Repository("stockBusinessDao")
public class StockBusinessDaoImpl extends ArmyBaseDao implements StockBusinessDao {

    public StockBusinessDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public @Nullable StockBusiness findBusiness(long stockId) {
        final Select stmt;
        stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockBusiness_.T)
                .from(StockBusiness_.T, AS, "t")
                .where(StockBusiness_.stockId.equal(SQLs::literal, stockId))
                .asQuery();

        return session().queryOne(stmt, StockBusiness.class);
    }

    @Override
    public List<Stock> queryStocksWithBusinessData() {
        final Select stmt;
        stmt = SQLs.query()
                .select(Stock_.id, Stock_.exchange, Stock_.code, Stock_.name)
                .from(Stock_.T, AS, "t")
                .where(SQLs.exists(stockIdSubQuery()))
                .orderBy(Stock_.id)
                .asQuery();

        return session().queryObjectList(stmt, Stock::new);
    }

    @Override
    public List<Stock> queryStocksMissing() {
        final Select stmt;
        stmt = SQLs.query()
                .select(Stock_.id, Stock_.exchange, Stock_.code, Stock_.name)
                .from(Stock_.T, AS, "t")
                .where(SQLs.notExists(stockIdSubQuery()))
                .orderBy(Stock_.id)
                .asQuery();

        return session().queryObjectList(stmt, Stock::new);
    }

    @Override
    public long countCoveredStocks() {
        final Select stmt;
        stmt = SQLs.query()
                .select(count(SQLs.DISTINCT, StockBusiness_.stockId).as("cnt"))
                .from(StockBusiness_.T, AS, "t")
                .asQuery();

        return session().queryOneNonNull(stmt, Long.class);
    }

    @Override
    public List<String> querySampleMissingStockCodes(int limit) {
        final Select stmt;
        stmt = SQLs.query()
                .select(Stock_.code)
                .from(Stock_.T, AS, "t")
                .where(SQLs.notExists(stockIdSubQuery()))
                .orderBy(Stock_.code)
                .limit(limit)
                .asQuery();

        return session().queryList(stmt, String.class);
    }

    @Override
    public void deleteByStocks(List<Long> stockIds) {
        if (stockIds.isEmpty()) {
            return;
        }

        final Delete stmt;
        stmt = Postgres.singleDelete()
                .deleteFrom(StockBusiness_.T, AS, "t")
                .where(StockBusiness_.stockId.in(SQLs::rowParam, stockIds))
                .asDelete();

        session().update(stmt);
    }

    /// Correlated `stock_id` subquery used by coverage checks.
    ///
    /// @see StockBusinessDaoImpl#queryStocksWithBusinessData
    /// @see StockBusinessDaoImpl#queryStocksMissing
    /// @see StockBusinessDaoImpl#querySampleMissingStockCodes
    private static SubQuery stockIdSubQuery() {
        return SQLs.subQuery()
                .select(StockBusiness_.stockId)
                .from(StockBusiness_.T, AS, "x")
                .where(StockBusiness_.stockId.equal(Stock_.id))
                .asQuery();
    }
}
