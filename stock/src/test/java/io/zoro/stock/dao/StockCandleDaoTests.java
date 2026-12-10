package io.zoro.stock.dao;

import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockCandle;
import io.zoro.stock.domain.StockSuspension;
import io.zoro.stock.domain.SuspensionSource;
import io.zoro.stock.support.CandleDateRange;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// {@link StockCandleDao} 集成测试。
public class StockCandleDaoTests extends AbstractDaoTests {

    @Test
    public void querySyncRange(@Autowired StockDao stockDao,
                               @Autowired StockCandleDao candleDao,
                               @Autowired StockSuspensionDao suspensionDao) {
        final LocalDate endDate;
        endDate = LocalDate.now();

        final Stock stock;
        stock = newStock(uniqueCode());
        stock.listingDate = LocalDate.of(2024, 1, 2);
        stockDao.save(stock);

        final CandleDateRange listingRange;
        listingRange = candleDao.querySyncRange(stock.id, endDate);
        assertNotNull(listingRange);
        assertEquals(stock.listingDate, listingRange.startDate());
        assertEquals(endDate, listingRange.endDate());

        final StockCandle candle;
        candle = new StockCandle();
        candle.stockId = stock.id;
        candle.date = LocalDate.of(2024, 1, 5);
        candleDao.save(candle);

        final CandleDateRange candleRange;
        candleRange = candleDao.querySyncRange(stock.id, endDate);
        assertNotNull(candleRange);
        assertEquals(candle.date, candleRange.startDate());
        assertEquals(endDate, candleRange.endDate());

        final Stock other;
        other = newStock(uniqueCode());
        other.listingDate = LocalDate.of(2024, 1, 2);
        stockDao.save(other);

        final StockCandle nextCandle;
        nextCandle = new StockCandle();
        nextCandle.stockId = other.id;
        nextCandle.date = LocalDate.of(2024, 1, 6);
        candleDao.save(nextCandle);

        final StockSuspension suspension;
        suspension = new StockSuspension();
        suspension.source = SuspensionSource.EASTMONEY;
        suspension.stockId = stock.id;
        suspension.suspendStartDate = LocalDate.of(2024, 1, 6);
        suspension.suspendEndDate = LocalDate.of(2099, 1, 1);
        suspensionDao.save(suspension);

        final CandleDateRange suspendedRange;
        suspendedRange = candleDao.querySyncRange(stock.id, endDate);
        assertNull(suspendedRange, "the next market date is inside the suspension");

        suspensionDao.updateField(StockSuspension.class, suspension.id,
                "suspendEndDate", LocalDate.of(2024, 1, 7));

        final CandleDateRange resumedRange;
        resumedRange = candleDao.querySyncRange(stock.id, endDate);
        assertNotNull(resumedRange);
        assertEquals(candle.date, resumedRange.startDate());

        final List<Stock> syncStocks;
        syncStocks = stockDao.queryStocksForCandleSync();
        assertTrue(syncStocks.stream().anyMatch(item -> item.id == stock.id),
                "a normal stock without a completed candle must be selected");
    }

}
