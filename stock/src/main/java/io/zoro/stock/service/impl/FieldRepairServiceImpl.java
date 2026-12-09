package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.*;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockSyncCheckpoint;
import io.zoro.stock.domain.SyncStatus;
import io.zoro.stock.domain.SyncTaskType;
import io.zoro.stock.service.FieldRepairService;
import io.zoro.stock.service.SyncPipelineService;
import io.zoro.stock.service.SyncSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/// Step 3 implementation: repair missing or mis-mapped fields.
///
/// One-time mapping corrections are guarded by a {@code FIELD_REPAIR} checkpoint so a restart
/// never reapplies them (which would, for example, double-scale already-corrected turnover).
/// Recurring gap checks run every startup to catch rows left incomplete by an interrupted run.
@Service("fieldRepairService")
public class FieldRepairServiceImpl extends ArmyBaseService implements FieldRepairService {

    private static final Logger LOG = LoggerFactory.getLogger(FieldRepairServiceImpl.class);

    private static final String ALL = "ALL";

    private final StockCandleDao candleDao;

    private final StockCompanyDao companyDao;

    private final StockBusinessDao businessDao;

    private final StockBusinessSegmentDao segmentDao;

    private final StockSyncCheckpointDao checkpointDao;

    private final SyncPipelineService pipeline;

    public FieldRepairServiceImpl(TransactionTemplate transactionTemplate, StockCandleDao candleDao,
                                  StockCompanyDao companyDao, StockBusinessDao businessDao,
                                  StockBusinessSegmentDao segmentDao, StockSyncCheckpointDao checkpointDao,
                                  SyncPipelineService pipeline) {
        super(transactionTemplate);

        this.candleDao = candleDao;
        this.companyDao = companyDao;
        this.businessDao = businessDao;
        this.segmentDao = segmentDao;

        this.checkpointDao = checkpointDao;
        this.pipeline = pipeline;

    }

    @Override
    public StockCandleDao getDao() {
        return this.candleDao;
    }

    @Override
    public void run(SyncSummary summary) {
        LOG.info("[step3] field repair start");

        if (!isRepairDone()) {
            runOneTimeMappingRepairs(summary);
        } else {
            LOG.info("[step3] one-time mapping repair already done, skip");
        }

        repairCandleGaps(summary);
        repairCompanyNullFields(summary);
        // Backfill the last two days of announcements and retry failed PDF transfers.
        this.pipeline.repairRecentAnnouncements(2);

        LOG.info("[step3] field repair done");
    }

    /*################################## one-time mapping repair ##################################*/

    /// @see FieldRepairServiceImpl#run
    private void runOneTimeMappingRepairs(SyncSummary summary) {
        long repaired = 0L;

        // 1) Tencent `turnover` was stored as a ratio; rescale every existing value to a percentage.
        final long turnoverRows;
        turnoverRows = this.transactionTemplate.executeNoNull(Isolation.READ_COMMITTED, false,
                _ -> this.candleDao.rescaleCandleTurnoverRatio());

        repaired += turnoverRows;

        LOG.info("[step3] rescaled {} candle turnover rows from ratio to percent", turnoverRows);

        // 2) Business segments were all classified as PRODUCT before the 分类类型 mapping fix;
        //    delete and re-pull for stocks that already carry business data.
        final List<Stock> businessStocks;
        businessStocks = businessStocks();

        if (!businessStocks.isEmpty()) {
            final List<Long> stockIds;
            stockIds = stockIdsOf(businessStocks);

            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
                this.segmentDao.deleteByStocks(stockIds);
                this.businessDao.deleteByStocks(stockIds);
            });
            summary.total += businessStocks.size();
            this.pipeline.runBusinessPhase(businessStocks, summary);
            repaired += businessStocks.size();
        }

        markRepairDone(repaired);
    }

    /// @see FieldRepairServiceImpl#run
    private boolean isRepairDone() {
        final StockSyncCheckpoint checkpoint;
        checkpoint = this.transactionTemplate.executeSingle(true,
                _ -> this.checkpointDao.findCheckpoint(SyncTaskType.FIELD_REPAIR, ALL));

        return checkpoint != null && checkpoint.status == SyncStatus.DONE;
    }

    /// @see FieldRepairServiceImpl#runOneTimeMappingRepairs
    private void markRepairDone(long doneCount) {
        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                _ -> upsertRepairCheckpoint(doneCount));
    }

    /// Create or update the FIELD_REPAIR checkpoint as DONE.
    ///
    /// @see FieldRepairServiceImpl#markRepairDone
    private void upsertRepairCheckpoint(long doneCount) {
        final StockSyncCheckpoint existing;
        existing = this.checkpointDao.findCheckpoint(SyncTaskType.FIELD_REPAIR, ALL);

        if (existing != null) {
            this.checkpointDao.updateCheckpointField(existing.id, "status", SyncStatus.DONE);
            this.checkpointDao.updateCheckpointField(existing.id, "doneCount", doneCount);
            this.checkpointDao.updateCheckpointField(existing.id, "finishedTime", LocalDateTime.now());

            return;
        }

        final LocalDateTime now;
        now = LocalDateTime.now();

        final StockSyncCheckpoint checkpoint;
        checkpoint = new StockSyncCheckpoint();

        checkpoint.taskType = SyncTaskType.FIELD_REPAIR;
        checkpoint.targetKey = ALL;
        checkpoint.status = SyncStatus.DONE;
        checkpoint.startedTime = now;

        checkpoint.finishedTime = now;
        checkpoint.doneCount = doneCount;

        this.checkpointDao.save(checkpoint);
    }

    /*################################## recurring gap repair ##################################*/

    /// @see FieldRepairServiceImpl#run
    private void repairCandleGaps(SyncSummary summary) {
        final List<Stock> gapStocks;
        gapStocks = this.transactionTemplate.executeSingleNoNull(true,
                _ -> this.candleDao.queryStocksWithCandleGap());

        if (gapStocks.isEmpty()) {
            return;
        }

        LOG.info("[step3] {} stocks have null derived fields on the latest candle, re-pulling", gapStocks.size());

        final List<Long> stockIds;
        stockIds = stockIdsOf(gapStocks);

        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                _ -> this.candleDao.deleteByStocks(stockIds));
        summary.total += gapStocks.size();
        this.pipeline.runCandlePhase(gapStocks, summary);
    }

    /// @see FieldRepairServiceImpl#run
    private void repairCompanyNullFields(SyncSummary summary) {
        final List<Stock> companyStocks;
        companyStocks = this.transactionTemplate.executeSingleNoNull(true,
                _ -> this.companyDao.queryStocksWithCompanyNullFields());

        if (companyStocks.isEmpty()) {
            return;
        }

        LOG.info("[step3] {} stocks have null company key fields, re-pulling", companyStocks.size());

        final List<Long> stockIds;
        stockIds = stockIdsOf(companyStocks);

        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                _ -> this.companyDao.deleteByStocks(stockIds));
        summary.total += companyStocks.size();
        this.pipeline.runCompanyPhase(companyStocks, summary);
    }

    /*################################## helpers ##################################*/

    /// Union of stocks already carrying a business intro or business segment row.
    ///
    /// @see FieldRepairServiceImpl#runOneTimeMappingRepairs
    private List<Stock> businessStocks() {
        return this.transactionTemplate.executeNoNull(Isolation.READ_COMMITTED, true,
                _ -> collectBusinessStocks());
    }

    /// Collect stocks carrying a business intro or business segment row.
    ///
    /// @see FieldRepairServiceImpl#businessStocks
    private List<Stock> collectBusinessStocks() {
        final Map<Long, Stock> merged;
        merged = new LinkedHashMap<>();

        for (Stock stock : this.businessDao.queryStocksWithBusinessData()) {
            merged.putIfAbsent(stock.id, stock);
        } // loop

        for (Stock stock : this.segmentDao.queryStocksWithSegments()) {
            merged.putIfAbsent(stock.id, stock);
        } // loop

        final List<Stock> stocks;
        stocks = new ArrayList<>(merged.values());
        return stocks;
    }

    /// @see FieldRepairServiceImpl#runOneTimeMappingRepairs
    /// @see FieldRepairServiceImpl#repairCandleGaps
    /// @see FieldRepairServiceImpl#repairCompanyNullFields
    private static List<Long> stockIdsOf(List<Stock> stocks) {
        final List<Long> ids;
        ids = new ArrayList<>(stocks.size());

        for (Stock stock : stocks) {
            ids.add(stock.id);
        } // loop

        return ids;
    }
}
