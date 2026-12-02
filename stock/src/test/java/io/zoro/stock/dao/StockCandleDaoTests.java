package io.zoro.stock.dao;

import io.zoro.stock.domain.AdjustType;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockCandle;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Integration tests for {@link StockCandleDao}.
public class StockCandleDaoTests extends AbstractDaoTests {

    @Test
    public void saveCandlesWithMaxCandleDateAndLastCandleClose(@Autowired StockDao stockDao,
                                                               @Autowired StockCandleDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final LocalDate first;
        first = LocalDate.of(2020, 1, 2);
        final LocalDate second;
        second = LocalDate.of(2020, 1, 3);
        final StockCandle firstCandle;
        firstCandle = newCandle(stock.id, first, BigDecimal.valueOf(10.500), null);
        final StockCandle secondCandle;
        secondCandle = newCandle(stock.id, second, BigDecimal.valueOf(11.000), BigDecimal.valueOf(10.500));
        dao.saveCandles(List.of(firstCandle, secondCandle));
        final LocalDate max;
        max = dao.maxCandleDate(stock.id);
        assertEquals(second, max, "maxCandleDate must return the latest trade date");
        final BigDecimal close;
        close = dao.lastCandleClose(stock.id);
        assertNotNull(close, "lastCandleClose must return the latest close price");
        assertEquals(0, BigDecimal.valueOf(11.000).compareTo(close));
    }

    @Test
    public void queryStocksWithCandleGap(@Autowired StockDao stockDao,
                                         @Autowired StockCandleDao dao) {
        final Stock gapped;
        gapped = newStock(uniqueCode());
        stockDao.saveStock(gapped);
        final LocalDate first;
        first = LocalDate.of(2020, 1, 2);
        final LocalDate second;
        second = LocalDate.of(2020, 1, 3);
        dao.saveCandles(List.of(
                newCandle(gapped.id, first, BigDecimal.valueOf(10.000), null),
                newCandle(gapped.id, second, BigDecimal.valueOf(10.500), null)));
        final Stock complete;
        complete = newStock(uniqueCode());
        stockDao.saveStock(complete);
        final StockCandle completeLatest;
        completeLatest = newCandle(complete.id, second, BigDecimal.valueOf(10.500), BigDecimal.valueOf(10.000));
        completeLatest.chgPct = BigDecimal.valueOf(5.0000);
        dao.saveCandles(List.of(
                newCandle(complete.id, first, BigDecimal.valueOf(10.000), null),
                completeLatest));
        final List<Stock> stocks;
        stocks = dao.queryStocksWithCandleGap();
        final boolean containsGapped;
        containsGapped = stocks.stream().anyMatch(item -> item.id == gapped.id);
        final boolean containsComplete;
        containsComplete = stocks.stream().anyMatch(item -> item.id == complete.id);
        assertTrue(containsGapped, "stock whose latest candle misses chgPct must be listed");
        assertFalse(containsComplete, "stock with a complete latest candle must not be listed");
    }

    @Test
    public void minCandleDateAndMaxCandleDate(@Autowired StockDao stockDao,
                                              @Autowired StockCandleDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final LocalDate tradeDate;
        tradeDate = LocalDate.of(2020, 1, 2);
        dao.saveCandles(List.of(newCandle(stock.id, tradeDate, BigDecimal.valueOf(10.000), null)));
        final LocalDate min;
        min = dao.minCandleDate();
        final LocalDate max;
        max = dao.maxCandleDate();
        assertNotNull(min, "minCandleDate must never be null once a candle exists");
        assertNotNull(max, "maxCandleDate must never be null once a candle exists");
        assertFalse(min.isAfter(tradeDate), "minCandleDate must not be later than the fixture");
        assertFalse(max.isBefore(tradeDate), "maxCandleDate must not be earlier than the fixture");
    }

    @Test
    public void queryStocksMissing(@Autowired StockDao stockDao,
                                   @Autowired StockCandleDao dao) {
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        dao.saveCandles(List.of(newCandle(covered.id, LocalDate.of(2020, 1, 2),
                BigDecimal.valueOf(10.000), null)));
        final List<Stock> stocks;
        stocks = dao.queryStocksMissing();
        final boolean containsMissing;
        containsMissing = stocks.stream().anyMatch(item -> item.id == missing.id);
        final boolean containsCovered;
        containsCovered = stocks.stream().anyMatch(item -> item.id == covered.id);
        assertTrue(containsMissing, "stock without candles must be listed");
        assertFalse(containsCovered, "stock with candles must not be listed");
    }

    @Test
    public void countCoveredStocks(@Autowired StockDao stockDao,
                                   @Autowired StockCandleDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        dao.saveCandles(List.of(newCandle(stock.id, LocalDate.of(2020, 1, 2),
                BigDecimal.valueOf(10.000), null)));
        assertTrue(dao.countCoveredStocks() >= 1L, "covered stock count must include the fixture");
    }

    @Test
    public void querySampleMissingStockCodes(@Autowired StockDao stockDao,
                                             @Autowired StockCandleDao dao) {
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        dao.saveCandles(List.of(newCandle(covered.id, LocalDate.of(2020, 1, 2),
                BigDecimal.valueOf(10.000), null)));
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final List<String> codes;
        codes = dao.querySampleMissingStockCodes(5);
        assertFalse(codes.isEmpty(), "at least one stock is missing candles");
        assertTrue(codes.size() <= 5, "query must honour the limit");
        assertFalse(codes.contains(covered.code), "covered stock code must not be sampled");
    }

    @Test
    public void deleteByStocks(@Autowired StockDao stockDao,
                               @Autowired StockCandleDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        dao.saveCandles(List.of(newCandle(stock.id, LocalDate.of(2020, 1, 2),
                BigDecimal.valueOf(10.000), null)));
        dao.deleteByStocks(List.of(stock.id));
        final LocalDate max;
        max = dao.maxCandleDate(stock.id);
        assertNull(max, "deleteByStocks must remove every candle of the stock");
        final boolean missing;
        missing = dao.queryStocksMissing().stream().anyMatch(item -> item.id == stock.id);
        assertTrue(missing, "stock must be missing candles after deletion");
    }

    /// The implementation updates through a raw JDBC connection in auto-commit mode, which
    /// bypasses both this test transaction and the rollback. Running it here would rewrite the
    /// real 8M-row `stock_candle` table, so it is verified manually instead.
    @Disabled("raw JDBC autocommit UPDATE bypasses the rollback transaction")
    @Test
    public void rescaleCandleTurnoverRatio(@Autowired StockCandleDao dao) {
        assertTrue(dao.rescaleCandleTurnoverRatio() >= 0L);
    }

    private static StockCandle newCandle(long stockId,
                                         LocalDate tradeDate,
                                         BigDecimal close,
                                         BigDecimal prevClose) {
        final StockCandle candle;
        candle = new StockCandle();
        candle.stockId = stockId;
        candle.tradeDate = tradeDate;
        candle.adjustType = AdjustType.QFQ;
        candle.open = close;
        candle.high = close;
        candle.low = close;
        candle.close = close;
        candle.prevClose = prevClose;
        candle.volume = BigDecimal.valueOf(1000.00);
        candle.amount = BigDecimal.valueOf(1000000.00);
        candle.amplitude = BigDecimal.valueOf(1.000);
        candle.changeAmount = BigDecimal.ZERO;
        candle.turnoverRate = BigDecimal.ONE;
        return candle;
    }

}
