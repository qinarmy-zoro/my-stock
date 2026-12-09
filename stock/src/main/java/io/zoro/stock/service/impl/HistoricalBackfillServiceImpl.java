package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.*;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.service.HistoricalBackfillService;
import io.zoro.stock.service.SyncPipelineService;
import io.zoro.stock.service.SyncSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/// Step 2 implementation: detect missing-coverage stocks and backfill their historical data.
///
/// Coverage is probed through the per-table DAOs; only the missing subset is passed to the
/// per-stock pipeline, whose idempotent phases fetch solely the tables each stock is missing.
@Service("historicalBackfillService")
public class HistoricalBackfillServiceImpl extends ArmyBaseService implements HistoricalBackfillService {

    private static final Logger LOG = LoggerFactory.getLogger(HistoricalBackfillServiceImpl.class);

    private final SyncPipelineService pipeline;

    private final StockDao stockDao;

    private final StockCompanyDao companyDao;

    private final StockCandleDao candleDao;

    private final StockBusinessDao businessDao;

    private final StockCapitalHoldingDao holdingDao;

    private final StockAnnouncementDao announcementDao;

    public HistoricalBackfillServiceImpl(TransactionTemplate transactionTemplate, SyncPipelineService pipeline,
                                         StockDao stockDao, StockCompanyDao companyDao, StockCandleDao candleDao,
                                         StockBusinessDao businessDao, StockCapitalHoldingDao holdingDao,
                                         StockAnnouncementDao announcementDao) {
        super(transactionTemplate);

        this.pipeline = pipeline;
        this.stockDao = stockDao;
        this.companyDao = companyDao;
        this.candleDao = candleDao;

        this.businessDao = businessDao;
        this.holdingDao = holdingDao;
        this.announcementDao = announcementDao;

    }

    @Override
    public void run(SyncSummary summary) {
        final List<Stock> missing;
        missing = missingCoverage();

        LOG.info("[step2] {} stocks missing coverage, backfilling", missing.size());

        if (!missing.isEmpty()) {
            summary.total += missing.size();
            this.pipeline.runPerStockPhases(missing, summary);
            this.pipeline.downloadPendingPdfs(200);
        }

        backfillIpoPrices(summary);

        LOG.info("[step2] backfill done");
    }

    /// @see io.army.spring.sync.ArmySyncBaseService#getDao
    @Override
    protected StockDao getDao() {
        return this.stockDao;
    }

    /// Union of stocks missing a company profile, candle, business intro, holding or announcement.
    ///
    /// @see HistoricalBackfillServiceImpl#run
    private List<Stock> missingCoverage() {
        return this.transactionTemplate.executeNoNull(Isolation.READ_COMMITTED, true,
                _ -> collectMissingCoverage());
    }

    /// Collect stocks missing a company profile, candle, business intro, holding or announcement.
    ///
    /// @see HistoricalBackfillServiceImpl#missingCoverage
    private List<Stock> collectMissingCoverage() {
        final Map<Long, Stock> merged;
        merged = new LinkedHashMap<>();

        for (Stock stock : this.companyDao.queryStocksMissing()) {
            merged.putIfAbsent(stock.id, stock);
        } // loop

        for (Stock stock : this.candleDao.queryStocksMissing()) {
            merged.putIfAbsent(stock.id, stock);
        } // loop

        for (Stock stock : this.businessDao.queryStocksMissing()) {
            merged.putIfAbsent(stock.id, stock);
        } // loop

        for (Stock stock : this.holdingDao.queryStocksMissing()) {
            merged.putIfAbsent(stock.id, stock);
        } // loop

        for (Stock stock : this.announcementDao.queryStocksMissing()) {
            merged.putIfAbsent(stock.id, stock);
        } // loop

        final List<Stock> missing;
        missing = new ArrayList<>(merged.values());
        return missing;
    }

    /// Backfill the issue price for stocks whose coverage is complete but `issue_price` is null.
    ///
    /// @see HistoricalBackfillServiceImpl#run
    private void backfillIpoPrices(SyncSummary summary) {
        final List<Stock> missing;
        missing = this.transactionTemplate.executeSingleNoNull(true,
                _ -> this.stockDao.queryStocksMissingIssuePrice());

        LOG.info("[step2] {} stocks missing issue price, backfilling", missing.size());

        if (missing.isEmpty()) {
            return;
        }

        summary.total += missing.size();

        this.pipeline.runIpoPhase(missing, summary);
    }
}
