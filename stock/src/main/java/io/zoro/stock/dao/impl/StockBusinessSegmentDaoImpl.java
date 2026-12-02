package io.zoro.stock.dao.impl;

import io.army.criteria.Delete;
import io.army.criteria.Select;
import io.army.criteria.SubQuery;
import io.army.criteria.impl.Postgres;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockBusinessSegmentDao;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockBusinessSegment;
import io.zoro.stock.domain.StockBusinessSegment_;
import io.zoro.stock.domain.Stock_;
import org.springframework.stereotype.Repository;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.army.criteria.impl.SQLs.AS;

/// Army-backed implementation of {@link StockBusinessSegmentDao}.
@Repository("stockBusinessSegmentDao")
public class StockBusinessSegmentDaoImpl extends ArmyBaseDao implements StockBusinessSegmentDao {

    public StockBusinessSegmentDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public Set<String> querySegmentKeys(long stockId) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockBusinessSegment_.T)
                .from(StockBusinessSegment_.T, AS, "t")
                .where(StockBusinessSegment_.stockId.equal(SQLs::literal, stockId))
                .asQuery();
        final List<StockBusinessSegment> list = session().queryObjectList(stmt, StockBusinessSegment::new);
        final Set<String> keys = new HashSet<>(list.size() * 2);
        for (StockBusinessSegment segment : list) {
            keys.add(StockBusinessSegmentDao.segmentKey(segment.reportDate, segment.segmentType, segment.segmentName));
        }
        return keys;
    }

    @Override
    public void saveSegments(List<StockBusinessSegment> segments) {
        if (!segments.isEmpty()) {
            session().batchSave(segments);
        }
    }

    @Override
    public List<Stock> queryStocksWithSegments() {
        final Select stmt = SQLs.query()
                .select(Stock_.id, Stock_.exchange, Stock_.code, Stock_.name)
                .from(Stock_.T, AS, "t")
                .where(SQLs.exists(stockIdSubQuery()))
                .orderBy(Stock_.id)
                .asQuery();
        return session().queryObjectList(stmt, Stock::new);
    }

    @Override
    public void deleteByStocks(List<Long> stockIds) {
        if (stockIds.isEmpty()) {
            return;
        }
        final Delete stmt;
        stmt = Postgres.singleDelete()
                .deleteFrom(StockBusinessSegment_.T, AS, "t")
                .where(StockBusinessSegment_.stockId.in(SQLs::rowParam, stockIds))
                .asDelete();
        session().update(stmt);
    }

    /// Correlated `stock_id` subquery used by coverage checks.
    private static SubQuery stockIdSubQuery() {
        final SubQuery stmt = SQLs.subQuery()
                .select(StockBusinessSegment_.stockId)
                .from(StockBusinessSegment_.T, AS, "x")
                .where(StockBusinessSegment_.stockId.equal(Stock_.id))
                .asQuery();
        return stmt;
    }

}
