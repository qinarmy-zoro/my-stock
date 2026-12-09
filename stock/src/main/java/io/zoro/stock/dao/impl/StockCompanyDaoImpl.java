package io.zoro.stock.dao.impl;

import io.army.criteria.Delete;
import io.army.criteria.Select;
import io.army.criteria.SubQuery;
import io.army.criteria.impl.Postgres;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockCompanyDao;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockCompany;
import io.zoro.stock.domain.StockCompany_;
import io.zoro.stock.domain.Stock_;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.util.List;

import static io.army.criteria.impl.SQLs.AS;
import static io.army.criteria.impl.SQLs.count;

/// Army-backed implementation of {@link StockCompanyDao}.
@Repository("stockCompanyDao")
public class StockCompanyDaoImpl extends ArmyBaseDao implements StockCompanyDao {

    public StockCompanyDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public @Nullable StockCompany findCompany(long stockId) {
        final Select stmt;
        stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockCompany_.T)
                .from(StockCompany_.T, AS, "t")
                .where(StockCompany_.stockId.equal(SQLs::literal, stockId))
                .asQuery();

        return session().queryOne(stmt, StockCompany.class);
    }

    @Override
    public List<Stock> queryStocksWithCompanyNullFields() {
        final Select stmt;
        stmt = SQLs.query()
                .select(Stock_.id, Stock_.exchange, Stock_.code, Stock_.name)
                .from(Stock_.T, AS, "t")
                .where(SQLs.exists(SQLs.subQuery()
                        .select(StockCompany_.stockId)
                        .from(StockCompany_.T, AS, "c")
                        .where(StockCompany_.stockId.equal(Stock_.id))
                        .and(StockCompany_.fullName.isNull().or(StockCompany_.listingDate.isNull()))
                        .asQuery()))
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
                .select(count(SQLs.DISTINCT, StockCompany_.stockId).as("cnt"))
                .from(StockCompany_.T, AS, "t")
                .asQuery();

        return session().queryOne(stmt, Long.class);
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
                .deleteFrom(StockCompany_.T, AS, "t")
                .where(StockCompany_.stockId.in(SQLs::rowParam, stockIds))
                .asDelete();

        session().update(stmt);
    }

    /// Correlated `stock_id` subquery used by coverage checks.
    ///
    /// @see StockCompanyDaoImpl#queryStocksMissing
    /// @see StockCompanyDaoImpl#querySampleMissingStockCodes
    private static SubQuery stockIdSubQuery() {
        return SQLs.subQuery()
                .select(StockCompany_.stockId)
                .from(StockCompany_.T, AS, "x")
                .where(StockCompany_.stockId.equal(Stock_.id))
                .asQuery();
    }
}
