package io.zoro.stock.dao.impl;

import io.army.criteria.Delete;
import io.army.criteria.LiteralMode;
import io.army.criteria.Select;
import io.army.criteria.SubQuery;
import io.army.criteria.impl.Postgres;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockCandleDao;
import io.zoro.stock.domain.*;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;

import static io.army.criteria.impl.SQLs.*;

/// Army-backed implementation of {@link StockCandleDao}.
@Repository("stockCandleDao")
public class StockCandleDaoImpl extends ArmyBaseDao implements StockCandleDao {

    private final DataSource dataSource;

    public StockCandleDaoImpl(SyncSessionContext sessionContext, DataSource dataSource) {
        super(sessionContext);
        this.dataSource = dataSource;
    }

    @Override
    public LocalDate maxCandleDate(long stockId) {
        final Select stmt = SQLs.query()
                .select(StockCandle_.tradeDate)
                .from(StockCandle_.T, AS, "t")
                .where(StockCandle_.stockId.equal(SQLs::literal, stockId))
                .and(StockCandle_.adjustType.equal(SQLs::literal, AdjustType.QFQ))
                .orderBy(StockCandle_.tradeDate.desc())
                .limit(1)
                .asQuery();
        return session().queryOne(stmt, LocalDate.class);
    }

    @Override
    public BigDecimal lastCandleClose(long stockId) {
        final Select stmt = SQLs.query()
                .select(StockCandle_.close)
                .from(StockCandle_.T, AS, "t")
                .where(StockCandle_.stockId.equal(SQLs::literal, stockId))
                .and(StockCandle_.adjustType.equal(SQLs::literal, AdjustType.QFQ))
                .orderBy(StockCandle_.tradeDate.desc())
                .limit(1)
                .asQuery();
        return session().queryOne(stmt, BigDecimal.class);
    }

    @Override
    public void saveCandles(List<StockCandle> candles) {
        if (!candles.isEmpty()) {
            session().batchSave(candles, LiteralMode.PREFERENCE);
        }
    }

    @Override
    public List<Stock> queryStocksWithCandleGap() {
        final Select stmt = SQLs.query()
                .select(Stock_.id, Stock_.exchange, Stock_.code, Stock_.name)
                .from(Stock_.T, AS, "t")
                .where(SQLs.exists(SQLs.subQuery()
                        .select(StockCandle_.stockId)
                        .from(StockCandle_.T, AS, "k")
                        .where(StockCandle_.stockId.equal(Stock_.id))
                        .and(StockCandle_.chgPct.isNull().or(StockCandle_.prevClose.isNull()))
                        .and(SQLs.notExists(newerCandleOf("k")))
                        .and(SQLs.exists(earlierCandleOf("k")))
                        .asQuery()))
                .orderBy(Stock_.id)
                .asQuery();
        return session().queryObjectList(stmt, Stock::new);
    }

    /// Candle columns are `updatable = false`, so Army cannot UPDATE them — write through JDBC directly.
    @Override
    public long rescaleCandleTurnoverRatio() {
        final long rows;
        try (Connection conn = this.dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            rows = stmt.executeUpdate(
                    "update stock_candle set turnover_rate = turnover_rate * 100 "
                            + "where turnover_rate is not null and stock_id in ("
                            + "select stock_id from stock_candle where turnover_rate is not null "
                            + "group by stock_id having max(turnover_rate) < 2)");
        } catch (SQLException e) {
            throw new IllegalStateException("rescale candle turnover ratio failed", e);
        }
        return rows;
    }

    @Override
    public LocalDate minCandleDate() {
        final Select stmt = SQLs.query()
                .select(min(StockCandle_.tradeDate).as("minDate"))
                .from(StockCandle_.T, AS, "t")
                .asQuery();
        return session().queryOne(stmt, LocalDate.class);
    }

    @Override
    public LocalDate maxCandleDate() {
        final Select stmt = SQLs.query()
                .select(max(StockCandle_.tradeDate).as("maxDate"))
                .from(StockCandle_.T, AS, "t")
                .asQuery();
        return session().queryOne(stmt, LocalDate.class);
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
                .select(count(SQLs.DISTINCT, StockCandle_.stockId).as("cnt"))
                .from(StockCandle_.T, AS, "t")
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

    @Override
    public void deleteByStocks(List<Long> stockIds) {
        if (stockIds.isEmpty()) {
            return;
        }
        final Delete stmt;
        stmt = Postgres.singleDelete()
                .deleteFrom(StockCandle_.T, AS, "t")
                .where(StockCandle_.stockId.in(SQLs::rowParam, stockIds))
                .asDelete();
        session().update(stmt);
    }

    /// Correlated `stock_id` subquery used by coverage checks.
    private static SubQuery stockIdSubQuery() {
        final SubQuery stmt = SQLs.subQuery()
                .select(StockCandle_.stockId)
                .from(StockCandle_.T, AS, "x")
                .where(StockCandle_.stockId.equal(Stock_.id))
                .asQuery();
        return stmt;
    }

    /// Candles of the same stock with a later trade date than the referenced alias.
    private static SubQuery newerCandleOf(String stockCandleAlias) {
        final SubQuery stmt = SQLs.subQuery()
                .select(StockCandle_.stockId)
                .from(StockCandle_.T, AS, "m")
                .where(StockCandle_.stockId.equal(SQLs.field(stockCandleAlias, StockCandle_.stockId)))
                .and(StockCandle_.tradeDate.greater(SQLs.field(stockCandleAlias, StockCandle_.tradeDate)))
                .asQuery();
        return stmt;
    }

    /// Candles of the same stock with an earlier trade date than the referenced alias.
    private static SubQuery earlierCandleOf(String stockCandleAlias) {
        final SubQuery stmt = SQLs.subQuery()
                .select(StockCandle_.stockId)
                .from(StockCandle_.T, AS, "n")
                .where(StockCandle_.stockId.equal(SQLs.field(stockCandleAlias, StockCandle_.stockId)))
                .and(StockCandle_.tradeDate.less(SQLs.field(stockCandleAlias, StockCandle_.tradeDate)))
                .asQuery();
        return stmt;
    }

}
