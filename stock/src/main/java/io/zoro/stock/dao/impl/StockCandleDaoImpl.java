package io.zoro.stock.dao.impl;

import io.army.criteria.Delete;
import io.army.criteria.Select;
import io.army.criteria.SubQuery;
import io.army.criteria.Update;
import io.army.criteria.impl.Postgres;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockCandleDao;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockCandle_;
import io.zoro.stock.domain.Stock_;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static io.army.criteria.impl.SQLs.*;

/// Army-backed implementation of {@link StockCandleDao}.
@Repository("stockCandleDao")
public class StockCandleDaoImpl extends ArmyBaseDao implements StockCandleDao {

    public StockCandleDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public @Nullable LocalDate maxCandleDate(long stockId) {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockCandle_.tradeDate)
                .from(StockCandle_.T, AS, "t")
                .where(StockCandle_.stockId.equal(SQLs::literal, stockId))
                .orderBy(StockCandle_.tradeDate.desc())
                .limit(CONST_1)
                .asQuery();

        return session().queryOne(stmt, LocalDate.class);
    }

    @Override
    public @Nullable BigDecimal lastCandleClose(long stockId) {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockCandle_.close)
                .from(StockCandle_.T, AS, "t")
                .where(StockCandle_.stockId.equal(SQLs::literal, stockId))
                .orderBy(StockCandle_.tradeDate.desc())
                .limit(CONST_1)
                .asQuery();

        return session().queryOne(stmt, BigDecimal.class);
    }

    @Override
    public List<Stock> queryStocksWithCandleGap() {
        final String k;
        k = "k";

        final Select stmt;
        stmt = SQLs.query()
                .select(Stock_.id, Stock_.exchange, Stock_.code, Stock_.name)
                .from(Stock_.T, AS, "t")
                .where(SQLs::exists, SQLs.subQuery()
                        .select(StockCandle_.stockId)
                        .from(StockCandle_.T, AS, k)
                        .where(StockCandle_.stockId.equal(Stock_.id))
                        .and(StockCandle_.chgPct.isNull().or(StockCandle_.prevClose.isNull()))
                        .and(SQLs::notExists, SQLs.subQuery()
                                .select(StockCandle_.stockId)
                                .from(StockCandle_.T, AS, "m")
                                .where(StockCandle_.stockId.equal(SQLs.field(k, StockCandle_.stockId)))
                                .and(StockCandle_.tradeDate.greater(SQLs.field(k, StockCandle_.tradeDate)))
                                .asQuery()
                        )
                        .and(SQLs::exists, SQLs.subQuery()
                                .select(StockCandle_.stockId)
                                .from(StockCandle_.T, AS, "n")
                                .where(StockCandle_.stockId.equal(SQLs.field(k, StockCandle_.stockId)))
                                .and(StockCandle_.tradeDate.less(SQLs.field(k, StockCandle_.tradeDate)))
                                .asQuery()
                        )
                        .asQuery()
                )
                .orderBy(Stock_.id)
                .asQuery();

        return session().queryObjectList(stmt, Stock::new);
    }

    /// Rescale every candle whose stock still carries a ratio-scale turnover rate.
    @Override
    public long rescaleCandleTurnoverRatio() {
        final Update stmt;
        stmt = Postgres.singleUpdate()
                .update(StockCandle_.T, AS, "t")
                .set(StockCandle_.turnoverRate, StockCandle_.turnoverRate.times(100))
                .where(StockCandle_.stockId::in, SQLs.subQuery()
                        .select(StockCandle_.stockId)
                        .from(StockCandle_.T, AS, "r")
                        .where(StockCandle_.turnoverRate.isNotNull())
                        .groupBy(StockCandle_.stockId)
                        .having(max(StockCandle_.turnoverRate).less(2))
                        .asQuery()
                )
                .and(StockCandle_.turnoverRate.isNotNull())
                .asUpdate();

        return session().update(stmt);
    }

    @Override
    public @Nullable LocalDate minCandleDate() {
        final Select stmt;
        stmt = SQLs.query()
                .select(min(StockCandle_.tradeDate).as("minDate"))
                .from(StockCandle_.T, AS, "t")
                .asQuery();

        return session().queryOne(stmt, LocalDate.class);
    }

    @Override
    public @Nullable LocalDate maxCandleDate() {
        final Select stmt;
        stmt = SQLs.query()
                .select(max(StockCandle_.tradeDate).as("maxDate"))
                .from(StockCandle_.T, AS, "t")
                .asQuery();

        return session().queryOne(stmt, LocalDate.class);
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
                .select(count(SQLs.DISTINCT, StockCandle_.stockId).as("cnt"))
                .from(StockCandle_.T, AS, "t")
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
                .deleteFrom(StockCandle_.T, AS, "t")
                .where(StockCandle_.stockId.in(SQLs::rowLiteral, stockIds))
                .asDelete();

        session().update(stmt);
    }

    /// Correlated `stock_id` subquery used by coverage checks.
    ///
    /// @see StockCandleDaoImpl#queryStocksMissing
    /// @see StockCandleDaoImpl#querySampleMissingStockCodes
    private static SubQuery stockIdSubQuery() {
        return SQLs.subQuery()
                .select(StockCandle_.stockId)
                .from(StockCandle_.T, AS, "x")
                .where(StockCandle_.stockId.equal(Stock_.id))
                .asQuery();
    }
}
