package io.zoro.stock.dao.impl;

import io.army.criteria.Insert;
import io.army.criteria.LiteralMode;
import io.army.criteria.Select;
import io.army.criteria.impl.Postgres;
import io.army.criteria.impl.SQLs;
import io.army.meta.TableMeta;
import io.army.session.SyncSession;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockSuspensionDao;
import io.zoro.stock.domain.StockSuspension;
import io.zoro.stock.domain.StockSuspension_;
import io.zoro.stock.domain.Stock_;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

import static io.army.criteria.impl.SQLs.AS;

/// Army-backed implementation of {@link StockSuspensionDao}.
@Repository("stockSuspensionDao")
public class StockSuspensionDaoImpl extends ArmyBaseDao implements StockSuspensionDao {

    public StockSuspensionDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public void batchSaveWithStockIdSubQuery(List<StockSuspension> list) {
        if (list.isEmpty()) {
            return;
        }

        final SyncSession session;
        session = session();

        final TableMeta<StockSuspension> tableMeta;
        tableMeta = tableMetaOf(session, list.getFirst());

        final Insert stmt;
        stmt = Postgres.singleInsert()
                .literalMode(LiteralMode.LITERAL)
                .insertInto(tableMeta)
                .defaultValue(StockSuspension_.stockId, SQLs.scalarSubQuery()
                        .select(Stock_.id)
                        .from(Stock_.T, AS, "t")
                        .where(Stock_.code.spaceEqual(SQLs::namedLiteral))
                        .and(Stock_.exchange.spaceEqual(SQLs::namedLiteral))
                        .asQuery()
                )
                .values(list)
                .onConflict()
                .doNothing()
                .asInsert();

        session.update(stmt);
    }

    @Override
    public List<Long> queryActiveStockIds(LocalDate date) {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockSuspension_.stockId)
                .from(StockSuspension_.T, AS, "t")
                .where(StockSuspension_.suspendStartDate.lessEqual(date))
                .and(StockSuspension_.resumeDate.isNull()
                        .or(StockSuspension_.resumeDate.greater(date)))
                .and(StockSuspension_.suspendEndDate.isNull()
                        .or(StockSuspension_.suspendEndDate.greaterEqual(date)))
                .and(SQLs.notExists(SQLs.subQuery()
                        .select(StockSuspension_.stockId)
                        .from(StockSuspension_.T, AS, "n")
                        .where(StockSuspension_.stockId.equal(SQLs.field("t", StockSuspension_.stockId)))
                        .and(StockSuspension_.suspendStartDate.greater(
                                SQLs.field("t", StockSuspension_.suspendStartDate)))
                        .asQuery()))
                .groupBy(StockSuspension_.stockId)
                .asQuery();

        return session().queryList(stmt, Long.class);
    }

}
