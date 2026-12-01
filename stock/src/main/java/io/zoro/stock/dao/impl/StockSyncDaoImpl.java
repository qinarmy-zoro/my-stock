package io.zoro.stock.dao.impl;

import io.army.criteria.Delete;
import io.army.criteria.Select;
import io.army.criteria.impl.Postgres;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSession;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockSyncDao;
import io.zoro.stock.domain.*;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static io.army.criteria.impl.SQLs.AS;

/// Army-backed implementation of {@link StockSyncDao}.
///
/// <p>Queries select whole rows through `select("t", PERIOD, table)` so that Army can map the
/// result back into the public-field domain objects. Single column updates reuse
/// `ArmySyncBaseDao#updateField`, which keeps `updateTime` / `version` handling inside Army.</p>
@Repository("stockSyncDao")
public class StockSyncDaoImpl extends ArmyBaseDao implements StockSyncDao {

    public StockSyncDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    private SyncSession session() {
        return this.sessionContext.currentSession();
    }

    /*################################## stock ##################################*/

    @Override
    public List<Stock> queryAllStocks() {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, Stock_.T)
                .from(Stock_.T, AS, "t")
                .orderBy(Stock_.id)
                .asQuery();
        return session().queryObjectList(stmt, Stock::new);
    }

    @Override
    public Stock findStock(String exchange, String code) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, Stock_.T)
                .from(Stock_.T, AS, "t")
                .where(Stock_.exchange.equal(SQLs::literal, exchange))
                .and(Stock_.code.equal(SQLs::literal, code))
                .asQuery();
        return session().queryOne(stmt, Stock.class);
    }

    @Override
    public void saveStock(Stock stock) {
        session().save(stock);
    }

    @Override
    public void updateStockField(long id, String fieldName, Object fieldValue) {
        updateField(Stock.class, id, fieldName, fieldValue);
    }

    /*################################## board / industry ##################################*/

    @Override
    public List<StockBoard> queryAllBoards() {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockBoard_.T)
                .from(StockBoard_.T, AS, "t")
                .asQuery();
        return session().queryObjectList(stmt, StockBoard::new);
    }

    @Override
    public void saveBoard(StockBoard board) {
        session().save(board);
    }

    @Override
    public List<StockIndustry> queryAllIndustries() {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockIndustry_.T)
                .from(StockIndustry_.T, AS, "t")
                .asQuery();
        return session().queryObjectList(stmt, StockIndustry::new);
    }

    @Override
    public void saveIndustry(StockIndustry industry) {
        session().save(industry);
    }

    /*################################## candle ##################################*/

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
            session().batchSave(candles);
        }
    }

    /*################################## company / business ##################################*/

    @Override
    public StockCompany findCompany(long stockId) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockCompany_.T)
                .from(StockCompany_.T, AS, "t")
                .where(StockCompany_.stockId.equal(SQLs::literal, stockId))
                .asQuery();
        return session().queryOne(stmt, StockCompany.class);
    }

    @Override
    public void saveCompany(StockCompany company) {
        session().save(company);
    }

    @Override
    public StockBusiness findBusiness(long stockId) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockBusiness_.T)
                .from(StockBusiness_.T, AS, "t")
                .where(StockBusiness_.stockId.equal(SQLs::literal, stockId))
                .asQuery();
        return session().queryOne(stmt, StockBusiness.class);
    }

    @Override
    public void saveBusiness(StockBusiness business) {
        session().save(business);
    }

    /*################################## business segment ##################################*/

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
            keys.add(segmentKey(segment.reportDate, segment.segmentType, segment.segmentName));
        }
        return keys;
    }

    @Override
    public void saveSegments(List<StockBusinessSegment> segments) {
        if (!segments.isEmpty()) {
            session().batchSave(segments);
        }
    }

    /// Build the unique key aligned with `uk_stock_business_segment`.
    public static String segmentKey(LocalDate reportDate, Object segmentType, String segmentName) {
        return reportDate + "|" + segmentType + "|" + segmentName;
    }

    /*################################## capital ##################################*/

    @Override
    public StockCapitalParty findCapitalParty(String name) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockCapitalParty_.T)
                .from(StockCapitalParty_.T, AS, "t")
                .where(StockCapitalParty_.name.equal(SQLs::literal, name))
                .asQuery();
        return session().queryOne(stmt, StockCapitalParty.class);
    }

    @Override
    public List<StockCapitalParty> queryAllCapitalParties() {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockCapitalParty_.T)
                .from(StockCapitalParty_.T, AS, "t")
                .asQuery();
        return session().queryObjectList(stmt, StockCapitalParty::new);
    }

    @Override
    public void saveCapitalParty(StockCapitalParty party) {
        session().save(party);
    }

    @Override
    public Set<String> queryHoldingKeys(long stockId) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockCapitalHolding_.T)
                .from(StockCapitalHolding_.T, AS, "t")
                .where(StockCapitalHolding_.stockId.equal(SQLs::literal, stockId))
                .asQuery();
        final List<StockCapitalHolding> list = session().queryObjectList(stmt, StockCapitalHolding::new);
        final Set<String> keys = new HashSet<>(list.size() * 2);
        for (StockCapitalHolding holding : list) {
            keys.add(holdingKey(holding.capitalPartyId, holding.holdingType, holding.reportDate));
        }
        return keys;
    }

    @Override
    public void saveHoldings(List<StockCapitalHolding> holdings) {
        if (!holdings.isEmpty()) {
            session().batchSave(holdings);
        }
    }

    /// Build the unique key aligned with `uk_stock_capital_holding`.
    public static String holdingKey(long capitalPartyId, Object holdingType, LocalDate reportDate) {
        return capitalPartyId + "|" + holdingType + "|" + reportDate;
    }

    /*################################## announcement ##################################*/

    @Override
    public Set<String> queryAnnouncementKeys(long stockId) {
        final Select stmt = SQLs.query()
                .select(StockAnnouncement_.announcementKey)
                .from(StockAnnouncement_.T, AS, "t")
                .where(StockAnnouncement_.stockId.equal(SQLs::literal, stockId))
                .asQuery();
        final List<String> keys = session().queryList(stmt, String.class);
        return new HashSet<>(keys);
    }

    @Override
    public LocalDateTime maxAnnouncementTime(long stockId) {
        final Select stmt = SQLs.query()
                .select(StockAnnouncement_.publishTime)
                .from(StockAnnouncement_.T, AS, "t")
                .where(StockAnnouncement_.stockId.equal(SQLs::literal, stockId))
                .orderBy(StockAnnouncement_.publishTime.desc())
                .limit(1)
                .asQuery();
        return session().queryOne(stmt, LocalDateTime.class);
    }

    @Override
    public void saveAnnouncement(StockAnnouncement announcement) {
        session().save(announcement);
    }

    @Override
    public List<StockAnnouncement> queryAnnouncementsByStatus(AnnouncementStatus status, int limit) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockAnnouncement_.T)
                .from(StockAnnouncement_.T, AS, "t")
                .where(StockAnnouncement_.downloadStatus.equal(SQLs::literal, status))
                .orderBy(StockAnnouncement_.id)
                .limit(limit)
                .asQuery();
        return session().queryObjectList(stmt, StockAnnouncement::new);
    }

    @Override
    public void updateAnnouncementField(long id, String fieldName, Object fieldValue) {
        updateField(StockAnnouncement.class, id, fieldName, fieldValue);
    }

    /*################################## repair (step 3) ##################################*/

    @Override
    public void deleteCandlesByStocks(List<Long> stockIds) {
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

    @Override
    public void deleteCompaniesByStocks(List<Long> stockIds) {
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

    @Override
    public void deleteBusinessByStocks(List<Long> stockIds) {
        if (stockIds.isEmpty()) {
            return;
        }
        // Delete segments before the intro row (segments reference the business conceptually).
        final Delete segmentStmt;
        segmentStmt = Postgres.singleDelete()
                .deleteFrom(StockBusinessSegment_.T, AS, "t")
                .where(StockBusinessSegment_.stockId.in(SQLs::rowParam, stockIds))
                .asDelete();
        session().update(segmentStmt);

        final Delete businessStmt;
        businessStmt = Postgres.singleDelete()
                .deleteFrom(StockBusiness_.T, AS, "t")
                .where(StockBusiness_.stockId.in(SQLs::rowParam, stockIds))
                .asDelete();
        session().update(businessStmt);
    }

    /*################################## checkpoint ##################################*/

    @Override
    public StockSyncCheckpoint findCheckpoint(SyncTaskType taskType, String targetKey) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockSyncCheckpoint_.T)
                .from(StockSyncCheckpoint_.T, AS, "t")
                .where(StockSyncCheckpoint_.taskType.equal(SQLs::literal, taskType))
                .and(StockSyncCheckpoint_.targetKey.equal(SQLs::literal, targetKey))
                .asQuery();
        return session().queryOne(stmt, StockSyncCheckpoint.class);
    }

    @Override
    public List<StockSyncCheckpoint> queryCheckpoints() {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockSyncCheckpoint_.T)
                .from(StockSyncCheckpoint_.T, AS, "t")
                .asQuery();
        return session().queryObjectList(stmt, StockSyncCheckpoint::new);
    }

    @Override
    public void saveCheckpoint(StockSyncCheckpoint checkpoint) {
        session().save(checkpoint);
    }

    @Override
    public void updateCheckpointField(long id, String fieldName, Object fieldValue) {
        updateField(StockSyncCheckpoint.class, id, fieldName, fieldValue);
    }

}
