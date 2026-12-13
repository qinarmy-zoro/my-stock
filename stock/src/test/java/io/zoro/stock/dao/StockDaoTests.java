package io.zoro.stock.dao;

import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockDelisted;
import io.zoro.stock.domain.StockStatus;
import io.zoro.stock.support.StockKeys;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.boot.test.context.SpringBootTest.UseMainMethod.ALWAYS;

/// {@link StockDao} 集成测试。
@SpringBootTest(useMainMethod = ALWAYS)
@Transactional
@Rollback
public class StockDaoTests extends DaoTestSupport {

    @Test
    public void saveStock(@Autowired StockDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        dao.save(stock);
        assertTrue(stock.id > 0L, "save must generate a Snowflake id");
        final Stock saved;
        saved = dao.findStock(stock.exchange, stock.code);
        assertNotNull(saved, "saved stock must be readable");
        assertEquals(stock.code, saved.code);
        assertEquals(stock.name, saved.name);
    }

    @Test
    public void findStock(@Autowired StockDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stock.issuePrice = BigDecimal.valueOf(11.5);
        dao.save(stock);
        final Stock found;
        found = dao.findStock(stock.exchange, stock.code);
        assertNotNull(found, "findStock must return the inserted stock");
        assertEquals(0, stock.issuePrice.compareTo(found.issuePrice));
        final Stock missing;
        missing = dao.findStock(stock.exchange, "NOT-EXIST");
        assertNull(missing, "findStock must return null for an unknown code");
    }

    @Test
    public void batchSaveWithOnConflictIgnore(@Autowired StockDao dao) {
        final String code;
        code = uniqueCode();

        final Stock first;
        first = newStock(code);
        first.name = "batch-original";
        final Stock second;
        second = newStock(uniqueCode());
        second.name = "batch-second";
        dao.batchSaveWithOnConflictDoNothing(List.of(first, second));

        final Stock duplicate;
        duplicate = newStock(code);
        duplicate.name = "batch-duplicate";
        dao.batchSaveWithOnConflictDoNothing(List.of(duplicate));

        final Stock saved;
        saved = dao.findStock(first.exchange, code);
        assertNotNull(saved, "the batch insert must survive");
        assertEquals("batch-original", saved.name, "the conflicting batch row must be skipped");
        final Stock other;
        other = dao.findStock(second.exchange, second.code);
        assertNotNull(other, "non-conflicting batch rows must be inserted");
    }

    @Test
    public void queryAllStocks(@Autowired StockDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        dao.save(stock);
        final List<Stock> stocks;
        stocks = dao.findAllWithIdSort(Stock.class, true);
        final boolean found;
        found = stocks.stream().anyMatch(item -> item.id == stock.id);
        assertTrue(found, "findAllWithIdSort must contain the inserted stock");
    }

    @Test
    public void updateDelistedStatus(@Autowired StockDao dao,
                                     @Autowired StockDelistedDao delistedDao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stock.status = StockStatus.STOPT;
        dao.save(stock);

        final LocalDate delistingDate;
        delistingDate = LocalDate.of(2024, 6, 3);
        final StockDelisted delisted;
        delisted = new StockDelisted();
        delisted.exchange = stock.exchange;
        delisted.code = stock.code;
        delisted.name = stock.name;
        delisted.delistingDate = delistingDate;
        delistedDao.batchSaveWithOnConflictDoNothing(List.of(delisted));

        dao.updateDelistedStatus();

        final Stock updated;
        updated = dao.findStock(stock.exchange, stock.code);
        assertNotNull(updated);
        assertEquals(StockStatus.DELISTED, updated.status);
        assertEquals(delistingDate, updated.delistingDate);
    }

    @Test
    public void queryStockForSyncData(@Autowired StockDao dao,
                                         @Autowired StockDelistedDao delistedDao) {
        final LocalDate today;
        today = LocalDate.now();

        final Stock normal;
        normal = newStock(uniqueCode());
        normal.listingDate = today.minusYears(1);
        dao.save(normal);

        final Stock unknown;
        unknown = newStock(uniqueCode());
        unknown.status = StockStatus.UNKNOWN;
        unknown.listingDate = today.minusYears(1);
        dao.save(unknown);

        final Stock futureListing;
        futureListing = newStock(uniqueCode());
        futureListing.listingDate = today.plusDays(5);
        dao.save(futureListing);

        final Stock futureDelisted;
        futureDelisted = newStock(uniqueCode());
        futureDelisted.listingDate = today.minusYears(1);
        dao.save(futureDelisted);
        final StockDelisted futureDelistedRow;
        futureDelistedRow = newDelisted(futureDelisted, today.plusDays(5));
        delistedDao.batchSaveWithOnConflictDoNothing(List.of(futureDelistedRow));

        final List<Stock> stocks;
        stocks = dao.queryStockForSyncData();
        assertTrue(stocks.stream().anyMatch(item -> item.id == normal.id),
                "a normal listed stock must be selected");
        assertTrue(stocks.stream().anyMatch(item -> item.id == futureDelisted.id),
                "a future delisting must not exclude the stock");
        assertFalse(stocks.stream().anyMatch(item -> item.id == unknown.id),
                "an unknown stock must not be selected");
        assertFalse(stocks.stream().anyMatch(item -> item.id == futureListing.id),
                "a stock not listed yet must not be selected");
    }

    //@Transactional(propagation = Propagation.REQUIRES_NEW)
    @Test
    //@Commit
    public void updateSuspensionStatus(@Autowired StockDao dao) {
        dao.updateSuspensionStatus();
    }

    private static StockDelisted newDelisted(Stock stock, LocalDate delistingDate) {
        final StockDelisted delisted;
        delisted = new StockDelisted();

        delisted.exchange = stock.exchange;
        delisted.code = stock.code;
        delisted.name = stock.name;
        delisted.delistingDate = delistingDate;
        return delisted;
    }

    @Test
    public void queryStockMap(@Autowired StockDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        dao.save(stock);

        final Map<String, Stock> map;
        map = dao.queryStockMap();
        final Stock found;
        found = map.get(StockKeys.stockKey(stock.exchange, stock.code));
        assertNotNull(found, "queryStockMap must use exchange|code as key");
        assertEquals(stock.id, found.id);
        assertEquals(stock.code, found.code);
        assertEquals(stock.name, found.name);
    }

    @Test
    public void queryStocksMissingIssuePrice(@Autowired StockDao dao) {
        final Stock missing;
        missing = newStock(uniqueCode());
        dao.save(missing);
        final Stock priced;
        priced = newStock(uniqueCode());
        priced.issuePrice = BigDecimal.TEN;
        dao.save(priced);
        final List<Stock> stocks;
        stocks = dao.queryStocksMissingIssuePrice();
        final boolean containsMissing;
        containsMissing = stocks.stream().anyMatch(item -> item.id == missing.id);
        final boolean containsPriced;
        containsPriced = stocks.stream().anyMatch(item -> item.id == priced.id);
        assertTrue(containsMissing, "stock without issue price must be listed");
        assertFalse(containsPriced, "stock with issue price must not be listed");
    }

    @Test
    public void updateNormalStatus(@Autowired StockDao dao) {
        dao.updateNormalStatus();
    }

}
