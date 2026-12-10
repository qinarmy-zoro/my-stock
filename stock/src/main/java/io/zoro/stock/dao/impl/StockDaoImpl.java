package io.zoro.stock.dao.impl;

import io.army.criteria.Expression;
import io.army.criteria.IPredicate;
import io.army.criteria.Select;
import io.army.criteria.Update;
import io.army.criteria.impl.Postgres;
import io.army.criteria.impl.SQLs;
import io.army.mapping.LocalDateType;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockDao;
import io.zoro.stock.domain.*;
import io.zoro.stock.support.StockKeys;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static io.army.criteria.impl.SQLs.*;

/// Army-backed implementation of {@link StockDao}.
@Repository("stockDao")
public class StockDaoImpl extends ArmyBaseDao implements StockDao {

    public StockDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public @Nullable Stock findStock(Exchange exchange, String code) {
        final Select stmt;
        stmt = SQLs.query()
                .select("t", SQLs.PERIOD, Stock_.T)
                .from(Stock_.T, AS, "t")
                .where(Stock_.exchange.equal(SQLs::literal, exchange))
                .and(Stock_.code.equal(SQLs::literal, code))
                .asQuery();

        return session().queryOne(stmt, Stock.class);
    }

    @Override
    public Map<String, Stock> queryStockMap() {
        final Select stmt;
        stmt = SQLs.query()
                .select("t", SQLs.PERIOD, Stock_.T)
                .from(Stock_.T, AS, "t")
                .asQuery();

        final List<Stock> stocks;
        stocks = session().queryObjectList(stmt, Stock::new);

        final Map<String, Stock> result;
        result = new HashMap<>();
        for (Stock stock : stocks) {
            result.put(StockKeys.stockKey(stock.exchange, stock.code), stock);
        } // loop

        return result;
    }

    @Override
    public long updateDelistedStatus() {
        final LocalDate today = LocalDate.now();

        final Update stmt;
        stmt = Postgres.singleUpdate()
                .update(Stock_.T, AS, "t")
                .set(Stock_.status, StockStatus.DELISTED)
                .set(Stock_.delistingDate, StockDelisted_.delistingDate)
                .from(StockDelisted_.T, AS, "d")
                .where(Stock_.exchange.equal(StockDelisted_.exchange))
                .and(Stock_.code.equal(StockDelisted_.code))
                .and(Stock_.status.notEqual(SQLs::literal, StockStatus.DELISTED))
                .and(StockDelisted_.delistingDate.isNotNull())
                .and(StockDelisted_.delistingDate.lessEqual(SQLs::literal, today))
                .asUpdate();

        return session().update(stmt);
    }

    @Override
    public long updateSuspensionStatus() {
        final LocalDate today = LocalDate.now();

        final String latest = "latest", w = "w";

        final Expression todayExpr = SQLs.literal(LocalDateType.INSTANCE, today);

        final IPredicate resumePredicate, endPredicate;
        endPredicate = StockSuspension_.suspendEndDate.isNotNull()
                .and(StockSuspension_.suspendEndDate.lessEqual(todayExpr));

        resumePredicate = StockSuspension_.suspendEndDate.isNotNull()
                .and(StockSuspension_.resumeDate.isNotNull())
                .and(StockSuspension_.resumeDate.lessEqual(todayExpr));

        final Update stmt;
        stmt = Postgres.singleUpdate()
                .with(w).as(ws -> ws.select(s -> s.space(Stock_.id)
                                        .comma(refField(latest, Stock_.STATUS))
                                )
                                .from(Stock_.T, AS, "t")
                                .join(SQLs.LATERAL, SQLs.subQuery()
                                        .select(StockSuspension_.stockId)
                                        .comma(SQLs.cases()
                                                .when(SQLs.bracket(endPredicate).or(SQLs.bracket(resumePredicate)))
                                                .then(StockStatus.NORMAL)
                                                .elseValue(StockStatus.STOPT)
                                                .end(Stock_.status.mappingType())
                                                .as(Stock_.STATUS)
                                        )
                                        .from(StockSuspension_.T, AS, "ss")
                                        .where(StockSuspension_.stockId.equal(Stock_.id))
                                        .orderBy(StockSuspension_.suspendStartDate.desc())
                                        .limit(CONST_1)
                                        .asQuery()
                                )
                                .as(latest).on(Stock_.id.equal(refField(latest, StockSuspension_.STOCK_ID)))
                                .where(Stock_.status.in(SQLs::rowLiteral, List.of(StockStatus.NORMAL, StockStatus.STOPT)))
                                .asQuery()
                ).space()
                .update(Stock_.T, AS, "t")
                .sets(us -> us.set(Stock_.status, refField(w, Stock_.STATUS)))
                .from(w)
                .where(Stock_.id.equal(refField(w, Stock_.ID)))
                .asUpdate();

        return session().update(stmt);
    }


    @Override
    public List<Stock> queryStocksForCandleSync() {

        final Expression todayExpr = SQLs.literal(LocalDateType.INSTANCE, LocalDate.now());

        final String maxDate = "maxDate", nextDay = "nextDay";

        final Select stmt;
        stmt = SQLs.query()
                .select(Stock_.id, Stock_.exchange, Stock_.code)
                .from(Stock_.T, AS, "t")
                .join(LATERAL, SQLs.subQuery()
                        .select(Stock_.id.as(StockCandle_.STOCK_ID))
                        .comma(cases()
                                .when(StockCandle_.date.isNull())
                                .then(Stock_.listingDate)
                                .elseValue(StockCandle_.date)
                                .end(StockCandle_.date.mappingType())
                                .as(StockCandle_.DATE)
                        )
                        .from(Stock_.T, AS, "st1")
                        .leftJoin(StockCandle_.T, AS, "st2").on(StockCandle_.stockId.equal(Stock_.id))
                        .where(Stock_.id.equal(field("t", Stock_.id)))
                        .orderBy(StockCandle_.date.desc())
                        .limit(CONST_1)
                        .asQuery()
                ).as(maxDate).on(refField(maxDate, StockCandle_.STOCK_ID).equal(Stock_.id))
                .leftJoin(StockDelisted_.T, AS, "d").on(Stock_.exchange.equal(StockDelisted_.exchange).and(Stock_.code.equal(StockDelisted_.code)))
                .leftJoin(LATERAL, SQLs.subQuery()
                        .select(s -> s.space(refField(maxDate, StockCandle_.STOCK_ID), StockCandle_.date))
                        .from(StockCandle_.T, AS, "st1")
                        .where(StockCandle_.stockId.notEqual(refField(maxDate, StockCandle_.STOCK_ID)))
                        .and(StockCandle_.date.greater(refField(maxDate, StockCandle_.DATE)))
                        .orderBy(StockCandle_.date)
                        .limit(CONST_1)
                        .asQuery()
                ).as(nextDay).on(refField(nextDay, StockCandle_.STOCK_ID).equal(Stock_.id))
                .where(Stock_.status.notEqual(SQLs::literal, StockStatus.UNKNOWN))
                .and(Stock_.listingDate.isNotNull())
                .and(Stock_.listingDate.lessEqual(todayExpr))
                .and(StockDelisted_.delistingDate.isNull()
                        .orGroup(refField(nextDay, StockCandle_.DATE).isNull(), StockDelisted_.delistingDate.greater(refField(nextDay, StockCandle_.DATE)))
                )
                .orderBy(Stock_.id)
                .asQuery();

        return session().queryObjectList(stmt, Stock::new);
    }

    @Override
    public List<Stock> queryStocksMissingIssuePrice() {
        final Select stmt;
        stmt = SQLs.query()
                .select(Stock_.id, Stock_.exchange, Stock_.code, Stock_.name)
                .from(Stock_.T, AS, "t")
                .where(Stock_.issuePrice.isNull())
                .orderBy(Stock_.id)
                .asQuery();

        return session().queryObjectList(stmt, Stock::new);
    }
}
