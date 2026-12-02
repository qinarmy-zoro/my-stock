package io.zoro.stock.service.impl;

import io.zoro.stock.domain.Stock;
import io.zoro.stock.service.HistoricalBackfillService;
import io.zoro.stock.service.SyncPipelineService;
import io.zoro.stock.service.SyncSummary;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/// Step 2 implementation: detect missing-coverage stocks and backfill their historical data.
///
/// <p>Coverage is probed with read-only JDBC (same approach as {@code FullSyncVerifier}) to
/// avoid materializing every row; only the missing subset is passed to the per-stock pipeline,
/// whose idempotent phases fetch solely the tables each stock is missing.</p>
@Service("historicalBackfillService")
public class HistoricalBackfillServiceImpl implements HistoricalBackfillService {

    private static final Logger LOG = LoggerFactory.getLogger(HistoricalBackfillServiceImpl.class);

    /// Stocks missing a row in any of these tables are considered to lack full historical data.
    private static final String MISSING_COVERAGE_SQL =
            "select s.id, s.exchange, s.code, s.name from stock s "
                    + "where not exists (select 1 from stock_company c where c.stock_id = s.id) "
                    + "or not exists (select 1 from stock_candle k where k.stock_id = s.id) "
                    + "or not exists (select 1 from stock_business b where b.stock_id = s.id) "
                    + "or not exists (select 1 from stock_capital_holding h where h.stock_id = s.id) "
                    + "or not exists (select 1 from stock_announcement a where a.stock_id = s.id) "
                    + "order by s.id";

    /// Stocks still lacking an IPO issue price. The IPO interface is separate from the per-stock
    /// phases, so it is backfilled on its own instead of dragging a stock through every phase.
    private static final String IPO_MISSING_SQL =
            "select s.id, s.exchange, s.code, s.name from stock s "
                    + "where s.issue_price is null "
                    + "order by s.id";

    private final SyncPipelineService pipeline;

    private final DataSource dataSource;

    public HistoricalBackfillServiceImpl(SyncPipelineService pipeline, DataSource dataSource) {
        this.pipeline = pipeline;
        this.dataSource = dataSource;
    }

    @Override
    public void run(SyncSummary summary) {
        final List<Stock> missing;
        missing = queryStocks(MISSING_COVERAGE_SQL);
        LOG.info("[step2] {} stocks missing coverage, backfilling", missing.size());
        if (!missing.isEmpty()) {
            summary.total += missing.size();
            this.pipeline.runPerStockPhases(missing, summary);
            this.pipeline.downloadPendingPdfs(200);
        }
        backfillIpoPrices(summary);
        LOG.info("[step2] backfill done");
    }

    /// Backfill the issue price for stocks whose coverage is complete but `issue_price` is null.
    private void backfillIpoPrices(SyncSummary summary) {
        final List<Stock> missing;
        missing = queryStocks(IPO_MISSING_SQL);
        LOG.info("[step2] {} stocks missing issue price, backfilling", missing.size());
        if (missing.isEmpty()) {
            return;
        }
        summary.total += missing.size();
        this.pipeline.runIpoPhase(missing, summary);
    }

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
            LOG.error("[step2] query missing stocks failed", e);
        }
        return stocks;
    }

}
