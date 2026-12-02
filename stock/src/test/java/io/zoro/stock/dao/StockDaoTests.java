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
        dao.saveStock(stock);
        assertTrue(stock.id > 0L, "saveStock must generate a Snowflake id");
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
        dao.saveStock(stock);
        final Stock found;
        found = dao.findStock(stock.exchange, stock.code);
        assertNotNull(found, "findStock must return the inserted stock");
        assertEquals(0, stock.issuePrice.compareTo(found.issuePrice));
        final Stock missing;
        missing = dao.findStock(stock.exchange, "NOT-EXIST");
        assertNull(missing, "findStock must return null for an unknown code");
    }

    @Test
    public void queryAllStocks(@Autowired StockDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        dao.saveStock(stock);
        final List<Stock> stocks;
        stocks = dao.queryAllStocks();
        final boolean found;
        found = stocks.stream().anyMatch(item -> item.id == stock.id);
        assertTrue(found, "queryAllStocks must contain the inserted stock");
    }

    @Test
    public void queryStocksMissingIssuePrice(@Autowired StockDao dao) {
        final Stock missing;
        missing = newStock(uniqueCode());
        dao.saveStock(missing);
        final Stock priced;
        priced = newStock(uniqueCode());
        priced.issuePrice = BigDecimal.TEN;
        dao.saveStock(priced);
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
