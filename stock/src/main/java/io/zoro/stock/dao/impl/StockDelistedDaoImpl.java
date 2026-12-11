package io.zoro.stock.dao.impl;

import io.army.criteria.Insert;
import io.army.criteria.LiteralMode;
import io.army.criteria.impl.Postgres;
import io.army.meta.TableMeta;
import io.army.session.SyncSession;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockDelistedDao;
import io.zoro.stock.domain.StockDelisted;
import io.zoro.stock.domain.StockDelisted_;
import io.zoro.stock.support.StockKeys;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static io.army.criteria.impl.Postgres.excluded;

/// 基于 Army 实现的 {@link StockDelistedDao}。
@Repository("stockDelistedDao")
public class StockDelistedDaoImpl extends ArmyBaseDao implements StockDelistedDao {

    public StockDelistedDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }


    @Override
    public void batchSaveOrUpdateDelisted(List<StockDelisted> list) {
        if (list.isEmpty()) {
            return;
        }

        final SyncSession session;
        session = session();

        final List<StockDelisted> rows;
        rows = deduplicate(list);

        final TableMeta<StockDelisted> tableMeta;
        tableMeta = tableMetaOf(session, rows.getFirst());

        final Insert stmt;
        stmt = Postgres.singleInsert()
                .literalMode(LiteralMode.LITERAL)
                .insertInto(tableMeta)
                .values(rows)
                .onConflict()
                .parens(s -> s.space(StockDelisted_.exchange)
                        .comma(StockDelisted_.code))
                .doUpdate()
                .set(StockDelisted_.delistingDate, excluded(StockDelisted_.delistingDate))
                .asInsert();

        session.update(stmt);
    }

    /// 同一批次内按 `(exchange, code)` 去重，避免 PostgreSQL
    /// `ON CONFLICT DO UPDATE` 在同一命令中命中同一行两次。
    ///
    /// @see StockDelistedDaoImpl#batchSaveOrUpdateDelisted
    private static List<StockDelisted> deduplicate(List<StockDelisted> list) {
        final Map<String, StockDelisted> unique;
        unique = new LinkedHashMap<>(list.size());

        for (StockDelisted item : list) {
            final String key;
            key = StockKeys.stockKey(item.exchange, item.code);

            final StockDelisted existing;
            existing = unique.putIfAbsent(key, item);
            if (existing != null && existing.delistingDate == null) {
                existing.delistingDate = item.delistingDate;
            }
        } // loop

        return new ArrayList<>(unique.values());
    }
}
