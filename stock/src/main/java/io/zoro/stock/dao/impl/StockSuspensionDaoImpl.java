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
import io.zoro.stock.support.StockKeys;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static io.army.criteria.impl.Postgres.excluded;
import static io.army.criteria.impl.SQLs.AS;

/// 基于 Army 实现的 {@link StockSuspensionDao}。
@Repository("stockSuspensionDao")
public class StockSuspensionDaoImpl extends ArmyBaseDao implements StockSuspensionDao {

    public StockSuspensionDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public void batchSaveOrUpdateSuspensions(List<StockSuspension> list) {
        if (list.isEmpty()) {
            return;
        }

        final SyncSession session;
        session = session();

        final List<StockSuspension> rows;
        rows = deduplicate(list);

        final TableMeta<StockSuspension> tableMeta;
        tableMeta = tableMetaOf(session, rows.getFirst());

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
                .values(rows)
                .onConflict()
                .parens(s -> s.space(StockSuspension_.stockId)
                        .comma(StockSuspension_.suspendStartDate)
                        .comma(StockSuspension_.source)
                )
                .doUpdate()
                .set(StockSuspension_.suspendEndDate, excluded(StockSuspension_.suspendEndDate))
                .asInsert();

        session.update(stmt);
    }

    /// 同一批次内按唯一键去重，保留第一条，并用后面的非空结束日补齐。
    ///
    /// PostgreSQL 的 `ON CONFLICT DO UPDATE` 不允许同一命令里出现两条相同冲突键，
    /// 因此必须在构造 INSERT 前消除批次内重复。
    ///
    /// @see StockSuspensionDaoImpl#batchSaveOrUpdateSuspensions
    private static List<StockSuspension> deduplicate(List<StockSuspension> list) {
        final Map<String, StockSuspension> unique;
        unique = new LinkedHashMap<>(list.size());

        for (StockSuspension item : list) {
            final String key;
            key = uniqueKey(item);

            final StockSuspension existing;
            existing = unique.putIfAbsent(key, item);
            if (existing != null && existing.suspendEndDate == null) {
                existing.suspendEndDate = item.suspendEndDate;
            }
        } // loop

        return new ArrayList<>(unique.values());
    }

    /// @see StockSuspensionDaoImpl#deduplicate
    private static String uniqueKey(StockSuspension item) {
        final String owner;
        if (item.stockId != null) {
            owner = String.valueOf(item.stockId);
        } else {
            owner = StockKeys.stockKey(item.exchange, item.code);
        }

        return item.source + "|" + owner + "|" + item.suspendStartDate;
    }

    @Override
    public List<Long> queryActiveStockIds(LocalDate date) {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockSuspension_.stockId)
                .from(StockSuspension_.T, AS, "t")
                .where(StockSuspension_.suspendStartDate.lessEqual(date))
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
