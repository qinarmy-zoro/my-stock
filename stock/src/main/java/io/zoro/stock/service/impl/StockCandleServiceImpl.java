package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockCandleDao;
import io.zoro.stock.dao.StockDao;
import io.zoro.stock.domain.PullType;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockCandle;
import io.zoro.stock.service.DataPullLogService;
import io.zoro.stock.service.StockCandleService;
import io.zoro.stock.support.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/// 从东方财富拉取未复权日 K 线并持久化。
@Service("stockCandleService")
public class StockCandleServiceImpl extends ArmyBaseService implements StockCandleService {

    private static final Logger LOG = LoggerFactory.getLogger(StockCandleServiceImpl.class);

    private final StockDao stockDao;

    private final StockCandleDao candleDao;

    private final DataPullLogService dataPullLogService;

    private final AkToolsClient akToolsClient;

    public StockCandleServiceImpl(TransactionTemplate transactionTemplate,
                                  StockDao stockDao, StockCandleDao candleDao,
                                  DataPullLogService dataPullLogService,
                                  AkToolsClient akToolsClient) {
        super(transactionTemplate);

        this.stockDao = stockDao;
        this.candleDao = candleDao;
        this.dataPullLogService = dataPullLogService;
        this.akToolsClient = akToolsClient;
    }

    @Override
    public StockCandleDao getDao() {
        return this.candleDao;
    }


    @Transactional(propagation = Propagation.NEVER)
    @Override
    public void syncCandles() {

        final LocalDateTime now = LocalDateTime.now();
        final LocalDate today = now.toLocalDate();

        if (dontNeedPullData(today)) {
            return;
        }

        final LocalDate endDate;
        endDate = DateUtils.lastCompletedTradeDate();

        final List<Stock> stocks;
        stocks = this.transactionTemplate.executeSingleNonNull(true,
                _ -> this.stockDao.queryStocksForCandleSync());

        for (Stock stock : stocks) {
            syncOneStock(stock, endDate);
        } // loop


        if (DateUtils.isNeedSavePullLog(now)) {
            this.dataPullLogService.savePullLog(today, PullType.CANDLE);
        }

    }


    /// @see StockCandleServiceImpl#syncCandles
    private boolean dontNeedPullData(LocalDate today) {
        final LocalDate lastTradeDate;
        lastTradeDate = this.transactionTemplate.executeSingle(true,
                _ -> this.candleDao.lastTradeDate());

        return DateUtils.isWeekdayAfterLastTradeDate(today, lastTradeDate)
                || this.dataPullLogService.existsPullLog(today, PullType.CANDLE);
    }

    /// @see StockCandleServiceImpl#syncCandles
    private void syncOneStock(Stock stock, LocalDate endDate) {
        final CandleDateRange range;
        range = this.transactionTemplate.executeSingle(true,
                _ -> this.candleDao.querySyncRange(stock.id, endDate));

        if (range == null || !range.isRange()) {
            return;
        }

        final List<AkDailyCandleInfo> rows;
        try {
            rows = this.akToolsClient.dailyCandles(stock.exchange, stock.code,
                    range.startDate(), range.endDate());
        } catch (AkToolsRateLimitException e) {
            LOG.warn("candle sync rate limited at {}, aborting this run: {}",
                    stock.code, e.getMessage());
            throw e;
        } catch (RuntimeException e) {
            LOG.warn("candle sync failed for {}: {}", stock.code, e.getMessage());
            return;
        }

        final List<StockCandle> candles;
        candles = rows.stream()
                .filter(row -> row.date != null)
                .map(row -> toDomain(stock.id, row))
                .toList();

        if (!candles.isEmpty()) {
            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                    _ -> this.candleDao.batchSaveWithOnConflictDoNothing(candles));
        }
    }

    /// @see StockCandleServiceImpl#syncOneStock
    private static StockCandle toDomain(long stockId, AkDailyCandleInfo info) {
        final StockCandle candle;
        candle = new StockCandle();

        candle.stockId = stockId;
        candle.date = info.date;
        candle.open = info.open;
        candle.close = info.close;
        candle.high = info.high;

        candle.low = info.low;
        candle.volume = info.volume;
        candle.amount = info.amount;
        candle.amplitude = info.amplitude;

        candle.changePct = info.changePct;
        candle.changeAmount = info.changeAmount;
        candle.turnoverRate = info.turnoverRate;

        return candle;
    }

}
