package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockDao;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.service.IncrementalSyncService;
import io.zoro.stock.service.SyncPipelineService;
import io.zoro.stock.service.SyncSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/// Step 1 implementation: latest incremental market sync with checkpoint resume.
///
/// <p>Each phase already resumes from its own boundary (for example candles from
/// {@code maxCandleDate + 1}, announcements from {@code maxAnnouncementTime - 7d}) and skips
/// stocks whose data is already stored, so killing the process halfway through and restarting
/// continues exactly from the breakpoint.</p>
@Service("incrementalSyncService")
public class IncrementalSyncServiceImpl extends ArmyBaseService implements IncrementalSyncService {

    private static final Logger LOG = LoggerFactory.getLogger(IncrementalSyncServiceImpl.class);

    private final StockDao dao;

    private final SyncPipelineService pipeline;

    public IncrementalSyncServiceImpl(TransactionTemplate transactionTemplate, StockDao dao,
                                      SyncPipelineService pipeline) {
        super(transactionTemplate);
        this.dao = dao;
        this.pipeline = pipeline;
    }

    @Override
    public StockDao getDao() {
        return this.dao;
    }

    @Override
    public void run(SyncSummary summary) {
        LOG.info("[step1] incremental sync start");
        this.pipeline.syncMarketListAndBoard(summary);

        final List<Stock> stocks;
        stocks = this.pipeline.allStocks();
        summary.total = stocks.size();
        LOG.info("[step1] {} stocks to process", stocks.size());

        this.pipeline.runPerStockPhases(stocks, summary);
        this.pipeline.downloadPendingPdfs(200);
        LOG.info("[step1] incremental sync done");
    }

}
