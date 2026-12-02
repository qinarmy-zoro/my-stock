package io.zoro.stock.dao;

import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockBusiness;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Integration tests for {@link StockBusinessDao}.
public class StockBusinessDaoTests extends AbstractDaoTests {

    @Test
    public void saveBusinessAndFindBusiness(@Autowired StockDao stockDao,
                                            @Autowired StockBusinessDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final StockBusiness business;
        business = newBusiness(stock.id);
        business.mainBusiness = "dao-test-main-business";
        dao.saveBusiness(business);
        assertTrue(business.id > 0L, "saveBusiness must generate a Snowflake id");
        final StockBusiness found;
        found = dao.findBusiness(stock.id);
        assertNotNull(found, "findBusiness must return the inserted business intro");
        assertTrue("dao-test-main-business".equals(found.mainBusiness));
    }

    @Test
    public void findBusinessMissing(@Autowired StockDao stockDao,
                                    @Autowired StockBusinessDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final StockBusiness missing;
        missing = dao.findBusiness(stock.id);
        assertNull(missing, "findBusiness must return null when no business intro exists");
    }

    @Test
    public void queryStocksWithBusinessData(@Autowired StockDao stockDao,
                                            @Autowired StockBusinessDao dao) {
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        dao.saveBusiness(newBusiness(covered.id));
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final List<Stock> stocks;
        stocks = dao.queryStocksWithBusinessData();
        final boolean containsCovered;
        containsCovered = stocks.stream().anyMatch(item -> item.id == covered.id);
        final boolean containsMissing;
        containsMissing = stocks.stream().anyMatch(item -> item.id == missing.id);
        assertTrue(containsCovered, "stock with business intro must be listed");
        assertFalse(containsMissing, "stock without business intro must not be listed");
    }

    @Test
    public void queryStocksMissing(@Autowired StockDao stockDao,
                                   @Autowired StockBusinessDao dao) {
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        dao.saveBusiness(newBusiness(covered.id));
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final List<Stock> stocks;
        stocks = dao.queryStocksMissing();
        final boolean containsMissing;
        containsMissing = stocks.stream().anyMatch(item -> item.id == missing.id);
        final boolean containsCovered;
        containsCovered = stocks.stream().anyMatch(item -> item.id == covered.id);
        assertTrue(containsMissing, "stock without business intro must be listed");
        assertFalse(containsCovered, "stock with business intro must not be listed");
    }

    @Test
    public void countCoveredStocks(@Autowired StockDao stockDao,
                                   @Autowired StockBusinessDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        dao.saveBusiness(newBusiness(stock.id));
        assertTrue(dao.countCoveredStocks() >= 1L, "covered stock count must include the fixture");
    }

    @Test
    public void querySampleMissingStockCodes(@Autowired StockDao stockDao,
                                             @Autowired StockBusinessDao dao) {
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        dao.saveBusiness(newBusiness(covered.id));
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final List<String> codes;
        codes = dao.querySampleMissingStockCodes(5);
        assertFalse(codes.isEmpty(), "at least one stock is missing a business intro");
        assertTrue(codes.size() <= 5, "query must honour the limit");
        assertFalse(codes.contains(covered.code), "covered stock code must not be sampled");
    }

    @Test
    public void deleteByStocks(@Autowired StockDao stockDao,
                               @Autowired StockBusinessDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        dao.saveBusiness(newBusiness(stock.id));
        dao.deleteByStocks(List.of(stock.id));
        final StockBusiness deleted;
        deleted = dao.findBusiness(stock.id);
        assertNull(deleted, "deleteByStocks must remove the business intro");
    }

    private static StockBusiness newBusiness(long stockId) {
        final StockBusiness business;
        business = new StockBusiness();
        business.stockId = stockId;
        business.source = "TEST";
        return business;
    }

}
