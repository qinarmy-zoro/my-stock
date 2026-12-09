package io.zoro.stock.dao;

import io.zoro.stock.domain.Stock;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Integration tests for {@link StockDao}.
public class StockDaoTests extends AbstractDaoTests {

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
        dao.batchSaveWithOnConflictIgnore(List.of(first, second));

        final Stock duplicate;
        duplicate = newStock(code);
        duplicate.name = "batch-duplicate";
        dao.batchSaveWithOnConflictIgnore(List.of(duplicate));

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

}
