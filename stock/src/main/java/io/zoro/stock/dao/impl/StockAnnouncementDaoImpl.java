package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.SubQuery;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockAnnouncementDao;
import io.zoro.stock.domain.*;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.army.criteria.impl.SQLs.*;

/// Army-backed implementation of {@link StockAnnouncementDao}.
@Repository("stockAnnouncementDao")
public class StockAnnouncementDaoImpl extends ArmyBaseDao implements StockAnnouncementDao {

    public StockAnnouncementDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public Set<String> queryAnnouncementKeys(long stockId) {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockAnnouncement_.announcementKey)
                .from(StockAnnouncement_.T, AS, "t")
                .where(StockAnnouncement_.stockId.equal(SQLs::literal, stockId))
                .asQuery();

        final List<String> keys;
        keys = session().queryList(stmt, String.class);

        return new HashSet<>(keys);
    }

    @Override
    public @Nullable LocalDateTime maxAnnouncementTime(long stockId) {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockAnnouncement_.publishTime)
                .from(StockAnnouncement_.T, AS, "t")
                .where(StockAnnouncement_.stockId.equal(SQLs::literal, stockId))
                .orderBy(StockAnnouncement_.publishTime.desc())
                .limit(1)
                .asQuery();

        return session().queryOne(stmt, LocalDateTime.class);
    }

    @Override
    public List<StockAnnouncement> queryAnnouncementsByStatus(AnnouncementStatus status, int limit) {
        final Select stmt;
        stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockAnnouncement_.T)
                .from(StockAnnouncement_.T, AS, "t")
                .where(StockAnnouncement_.downloadStatus.equal(SQLs::literal, status))
                .orderBy(StockAnnouncement_.id)
                .limit(limit)
                .asQuery();

        return session().queryObjectList(stmt, StockAnnouncement::new);
    }

    @Override
    public List<StockAnnouncement> queryDownloadable(int maxRetryCount, int limit) {
        final Select stmt;
        stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockAnnouncement_.T)
                .from(StockAnnouncement_.T, AS, "t")
                .where(StockAnnouncement_.downloadStatus.equal(SQLs::literal, AnnouncementStatus.PENDING)
                        .or(StockAnnouncement_.downloadStatus.equal(SQLs::literal, AnnouncementStatus.FAILED)
                                .and(StockAnnouncement_.retryCount.less(SQLs::literal, maxRetryCount))))
                .orderBy(StockAnnouncement_.publishTime.desc(), StockAnnouncement_.id)
                .limit(limit)
                .asQuery();

        return session().queryObjectList(stmt, StockAnnouncement::new);
    }

    @Override
    public void updateAnnouncementField(long id, String fieldName, Object fieldValue) {
        updateField(StockAnnouncement.class, id, fieldName, fieldValue);
    }

    @Override
    public long countAnnouncements(AnnouncementStatus status) {
        final Select stmt;
        stmt = SQLs.query()
                .select(countAsterisk().as("cnt"))
                .from(StockAnnouncement_.T, AS, "t")
                .where(StockAnnouncement_.downloadStatus.equal(SQLs::literal, status))
                .asQuery();

        return session().queryOne(stmt, Long.class);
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
                .select(count(SQLs.DISTINCT, StockAnnouncement_.stockId).as("cnt"))
                .from(StockAnnouncement_.T, AS, "t")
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

    /// Correlated `stock_id` subquery used by coverage checks.
    ///
    /// @see StockAnnouncementDaoImpl#queryStocksMissing
    /// @see StockAnnouncementDaoImpl#querySampleMissingStockCodes
    private static SubQuery stockIdSubQuery() {
        final SubQuery stmt;
        stmt = SQLs.subQuery()
                .select(StockAnnouncement_.stockId)
                .from(StockAnnouncement_.T, AS, "x")
                .where(StockAnnouncement_.stockId.equal(Stock_.id))
                .asQuery();
        return stmt;
    }
}
