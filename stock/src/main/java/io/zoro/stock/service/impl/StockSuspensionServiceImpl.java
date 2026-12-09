package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockDao;
import io.zoro.stock.dao.StockSuspensionDao;
import io.zoro.stock.dao.StockSuspensionSyncDao;
import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockSuspension;
import io.zoro.stock.domain.StockSuspensionSync;
import io.zoro.stock.service.StockSuspensionService;
import io.zoro.stock.support.AkSuspensionInfo;
import io.zoro.stock.support.AkToolsClient;
import io.zoro.stock.support.StockKeys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/// Pulls suspension/resumption records and stores them in `stock_suspension`.
@Service("stockSuspensionService")
public class StockSuspensionServiceImpl extends ArmyBaseService implements StockSuspensionService {

    private static final Logger LOG = LoggerFactory.getLogger(StockSuspensionServiceImpl.class);

    /// Market closes at 15:00; today's data is only complete five hours later.
    private static final LocalTime SYNC_CUTOFF = LocalTime.of(20, 0);

    /// Earliest date used for the first full historical backfill.
    private static final LocalDate INITIAL_SYNC_DATE = LocalDate.of(2010, 1, 1);

    /// Date-level parallelism; more threads only contend on the API limiter and DB pool.
    private static final int SYNC_THREADS = 3;

    private final AkToolsClient akToolsClient;

    private final StockDao stockDao;

    private final StockSuspensionDao suspensionDao;

    private final StockSuspensionSyncDao syncDao;

    public StockSuspensionServiceImpl(TransactionTemplate transactionTemplate, AkToolsClient akToolsClient,
                                      StockDao stockDao, StockSuspensionDao suspensionDao,
                                      StockSuspensionSyncDao syncDao) {
        super(transactionTemplate);

        this.akToolsClient = akToolsClient;
        this.stockDao = stockDao;
        this.suspensionDao = suspensionDao;
        this.syncDao = syncDao;
    }

    @Override
    public StockSuspensionDao getDao() {
        return this.suspensionDao;
    }

    @Transactional(propagation = Propagation.NEVER)
    @Override
    public void syncTodaySuspensions() {
        final LocalDate endDate;
        endDate = endDate();

        final StockSuspensionSync latest;
        latest = this.transactionTemplate.executeSingle(true,
                _ -> this.syncDao.findLatest());

        final LocalDate startDate;
        if (latest == null) {
            startDate = INITIAL_SYNC_DATE;
        } else {
            startDate = latest.id.plusDays(1);
        }

        if (startDate.isAfter(endDate)) {
            return;
        }

        Map<String, Stock> stocks;
        stocks = this.transactionTemplate.executeSingleNoNull(true,
                _ -> this.stockDao.queryStockMap());

        final Map<String, Stock> sharedStocks;
        sharedStocks = Map.copyOf(stocks);

        stocks.clear();

        final int taskCount;
        taskCount = (int) ChronoUnit.DAYS.between(startDate, endDate) + 1;

        final List<Callable<Void>> tasks;
        tasks = new ArrayList<>(taskCount);
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            final LocalDate syncDate;
            syncDate = date;

            tasks.add(() -> {
                syncOneDate(syncDate, sharedStocks);
                return null;
            });
        } // loop

        final ThreadFactory threadFactory;
        threadFactory = Thread.ofVirtual().name("suspension-sync-", 0).factory();

        try (ExecutorService executor = Executors.newFixedThreadPool(SYNC_THREADS, threadFactory)) {
            executor.invokeAll(tasks);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("suspension synchronization interrupted", e);
        }
    }

    /// @see StockSuspensionServiceImpl#syncTodaySuspensions
    private static LocalDate endDate() {
        final LocalDate today;
        today = LocalDate.now();

        final LocalDate endDate;
        if (LocalTime.now().isBefore(SYNC_CUTOFF)) {
            endDate = today.minusDays(1);
        } else {
            endDate = today;
        }

        return endDate;
    }

    /// @see StockSuspensionServiceImpl#syncTodaySuspensions
    private void syncOneDate(LocalDate date, Map<String, Stock> stocks) {
        final List<AkSuspensionInfo> rows;
        try {
            rows = this.akToolsClient.suspendedStocks(date);
        } catch (RuntimeException e) {
            LOG.warn("suspension sync failed for {}: {}", date, e.getMessage());
            return;
        }

        final List<StockSuspension> suspensions;
        suspensions = toSuspensions(rows, stocks);

        try {
            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
                this.suspensionDao.batchSaveWithStockIdSubQuery(suspensions);
                markSynced(date);
            });
        } catch (RuntimeException e) {
            LOG.warn("suspension save failed for {}: {}", date, e.getMessage());
        }
    }

    /// @see StockSuspensionServiceImpl#syncOneDate
    private void markSynced(LocalDate date) {
        final StockSuspensionSync completed;
        completed = new StockSuspensionSync();
        completed.id = date;

        this.syncDao.batchSaveWithOnConflictDoNothing(List.of(completed));
    }

    /// @see StockSuspensionServiceImpl#syncOneDate
    private static List<StockSuspension> toSuspensions(List<AkSuspensionInfo> rows, Map<String, Stock> stocks) {
        return rows.stream()
                .filter(row -> row.source != null && row.code != null
                        && row.suspendStartDate != null && row.exchangeCode != null)
                .filter(row -> stocks.containsKey(StockKeys.stockKey(row.exchangeCode, row.code)))
                .sorted(Comparator.comparing(row -> row.suspendStartDate))
                .map(row -> toDomain(row, row.exchangeCode))
                .toList();
    }

    /// @see StockSuspensionServiceImpl#toSuspensions
    private static StockSuspension toDomain(AkSuspensionInfo info, Exchange exchange) {
        final StockSuspension suspension;
        suspension = new StockSuspension();

        suspension.source = info.source;
        suspension.code = info.code;
        suspension.name = info.name;
        suspension.exchange = exchange;

        suspension.suspendStartDate = info.suspendStartDate;
        suspension.suspendEndDate = info.suspendEndDate;
        suspension.resumeDate = info.resumeDate;
        suspension.expectedResumeDate = info.expectedResumeDate;

        suspension.sourceSequence = info.sequence;
        suspension.suspendPeriod = info.suspendPeriod;
        suspension.suspendReason = info.suspendReason;
        suspension.suspendDescription = info.suspendDescription;

        suspension.market = info.market;
        suspension.marketType = info.marketType;
        suspension.marketValue = info.marketValue;
        suspension.announcementDate = info.announcementDate;
        suspension.announcementTime = info.announcementTime;

        suspension.securityType = info.securityType;
        suspension.skipFlag = info.skip;

        return suspension;
    }

}
