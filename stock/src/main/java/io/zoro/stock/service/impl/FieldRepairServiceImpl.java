package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockSyncDao;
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

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/// Step 3 implementation: repair missing or mis-mapped fields.
///
/// <p>One-time mapping corrections are guarded by a {@code FIELD_REPAIR} checkpoint so a restart
/// never reapplies them (which would, for example, double-scale already-corrected turnover).
/// Recurring gap checks run every startup to catch rows left incomplete by an interrupted run.</p>
@Service("fieldRepairService")
public class FieldRepairServiceImpl extends ArmyBaseService implements FieldRepairService {

    private static final Logger LOG = LoggerFactory.getLogger(FieldRepairServiceImpl.class);

    private static final String ALL = "ALL";

    /// Stocks whose latest candle (with at least two rows) is missing a derived field — a data gap.
    private static final String CANDLE_GAP_SQL =
            "select s.id, s.exchange, s.code, s.name from stock s "
                    + "join (select stock_id, max(trade_date) md, count(*) cnt from stock_candle group by stock_id) x "
                    + "  on x.stock_id = s.id "
                    + "join stock_candle k on k.stock_id = s.id and k.trade_date = x.md "
                    + "where x.cnt > 1 and (k.chg_pct is null or k.prev_close is null) "
                    + "order by s.id";

    /// Company profiles missing a key field that the provider always returns for valid stocks.
    private static final String COMPANY_NULL_SQL =
            "select s.id, s.exchange, s.code, s.name from stock s "
                    + "join stock_company c on c.stock_id = s.id "
                    + "where c.full_name is null or c.listing_date is null "
                    + "order by s.id";

    /// Stocks that already carry (potentially mis-mapped) business data — re-pull after the fix.
    /// Only checking `stock_business` would miss stocks that stored segments without an intro row.
    private static final String BUSINESS_STOCKS_SQL =
            "select s.id, s.exchange, s.code, s.name from stock s "
                    + "where exists (select 1 from stock_business b where b.stock_id = s.id) "
                    + "or exists (select 1 from stock_business_segment g where g.stock_id = s.id) "
                    + "order by s.id";

    private final StockSyncDao dao;

    private final SyncPipelineService pipeline;

    private final DataSource dataSource;

    public FieldRepairServiceImpl(TransactionTemplate transactionTemplate, StockSyncDao dao,
                                  SyncPipelineService pipeline, DataSource dataSource) {
        super(transactionTemplate);
        this.dao = dao;
        this.pipeline = pipeline;
        this.dataSource = dataSource;
    }

    @Override
    public StockSyncDao getDao() {
        return this.dao;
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
        this.pipeline.downloadPendingPdfs(200);
        LOG.info("[step3] field repair done");
    }

    /*################################## one-time mapping repair ##################################*/

    private void runOneTimeMappingRepairs(SyncSummary summary) {
        long repaired = 0L;

        // 1) Tencent `turnover` was stored as a ratio; rescale every existing value to a percentage.
        //    Candle columns are `updatable = false`, so Army cannot UPDATE them — use JDBC directly.
        final long turnoverRows;
        turnoverRows = bulkFixTurnoverRatio();
        repaired += turnoverRows;
        LOG.info("[step3] rescaled {} candle turnover rows from ratio to percent", turnoverRows);

        // 2) Business segments were all classified as PRODUCT before the 分类类型 mapping fix;
        //    delete and re-pull for stocks that already carry business data.
        final List<Stock> businessStocks;
        businessStocks = queryStocks(BUSINESS_STOCKS_SQL);
        if (!businessStocks.isEmpty()) {
            final List<Long> stockIds = stockIdsOf(businessStocks);
            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                    _ -> this.dao.deleteBusinessByStocks(stockIds));
            summary.total += businessStocks.size();
            this.pipeline.runBusinessPhase(businessStocks, summary);
            repaired += businessStocks.size();
        }

        markRepairDone(repaired);
    }

    /// Rescale historically stored turnover ratios to percentages in one bulk statement.
    ///
    /// <p>Tencent `stock_zh_a_hist_tx` reports `turnover` as a fraction (0.011 = 1.1 %), but an
    /// older code generation stored it verbatim, so the table mixes fraction series and percent
    /// series. The two are separable per stock: every A-share exceeds 2 % turnover on some day of
    /// its history, so a stock whose whole stored series never reaches 2 is a fraction series.
    /// Series already stored as percentages are left untouched, so this never double-scales.</p>
    private long bulkFixTurnoverRatio() {
        try (Connection conn = this.dataSource.getConnection();
             Statement stmt = conn.createStatement()) {
            return stmt.executeUpdate(
                    "update stock_candle set turnover_rate = turnover_rate * 100 "
                            + "where turnover_rate is not null and stock_id in ("
                            + "select stock_id from stock_candle where turnover_rate is not null "
                            + "group by stock_id having max(turnover_rate) < 2)");
        } catch (SQLException e) {
            throw new IllegalStateException("[step3] turnover ratio repair failed", e);
        }
    }

    private boolean isRepairDone() {
        final StockSyncCheckpoint checkpoint;
        checkpoint = this.transactionTemplate.execute(Isolation.READ_COMMITTED, true,
                _ -> this.dao.findCheckpoint(SyncTaskType.FIELD_REPAIR, ALL));
        return checkpoint != null && checkpoint.status == SyncStatus.DONE;
    }

    private void markRepairDone(long doneCount) {
        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
            final StockSyncCheckpoint existing;
            existing = this.dao.findCheckpoint(SyncTaskType.FIELD_REPAIR, ALL);
            if (existing == null) {
                final StockSyncCheckpoint checkpoint = new StockSyncCheckpoint();
                checkpoint.taskType = SyncTaskType.FIELD_REPAIR;
                checkpoint.targetKey = ALL;
                checkpoint.status = SyncStatus.DONE;
                checkpoint.startedTime = LocalDateTime.now();
                checkpoint.finishedTime = LocalDateTime.now();
                checkpoint.doneCount = doneCount;
                this.dao.saveCheckpoint(checkpoint);
            } else {
                this.dao.updateCheckpointField(existing.id, "status", SyncStatus.DONE);
                this.dao.updateCheckpointField(existing.id, "doneCount", doneCount);
                this.dao.updateCheckpointField(existing.id, "finishedTime", LocalDateTime.now());
            }
        });
    }

    /*################################## recurring gap repair ##################################*/

    private void repairCandleGaps(SyncSummary summary) {
        final List<Stock> gapStocks;
        gapStocks = queryStocks(CANDLE_GAP_SQL);
        if (gapStocks.isEmpty()) {
            return;
        }
        LOG.info("[step3] {} stocks have null derived fields on the latest candle, re-pulling", gapStocks.size());
        final List<Long> stockIds = stockIdsOf(gapStocks);
        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                _ -> this.dao.deleteCandlesByStocks(stockIds));
        summary.total += gapStocks.size();
        this.pipeline.runCandlePhase(gapStocks, summary);
    }

    private void repairCompanyNullFields(SyncSummary summary) {
        final List<Stock> companyStocks;
        companyStocks = queryStocks(COMPANY_NULL_SQL);
        if (companyStocks.isEmpty()) {
            return;
        }
        LOG.info("[step3] {} stocks have null company key fields, re-pulling", companyStocks.size());
        final List<Long> stockIds = stockIdsOf(companyStocks);
        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                _ -> this.dao.deleteCompaniesByStocks(stockIds));
        summary.total += companyStocks.size();
        this.pipeline.runCompanyPhase(companyStocks, summary);
    }

    /*################################## helpers ##################################*/

    private List<Stock> queryStocks(String sql) {
        final List<Stock> stocks = new ArrayList<>();
        try (Connection conn = this.dataSource.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                final Stock stock = new Stock();
                stock.id = rs.getLong(1);
                stock.exchange = rs.getString(2);
                stock.code = rs.getString(3);
                stock.name = rs.getString(4);
                stocks.add(stock);
            }
        } catch (SQLException e) {
            LOG.error("[step3] query stocks failed: {}", sql, e);
        }
        return stocks;
    }

    private static List<Long> stockIdsOf(List<Stock> stocks) {
        final List<Long> ids = new ArrayList<>(stocks.size());
        for (Stock stock : stocks) {
            ids.add(stock.id);
        }
        return ids;
    }

}
