package io.zoro.stock.dao;

import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockCompany;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Integration tests for {@link StockCompanyDao}.
public class StockCompanyDaoTests extends AbstractDaoTests {

    @Test
    public void saveCompanyAndFindCompany(@Autowired StockDao stockDao,
                                          @Autowired StockCompanyDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final StockCompany company;
        company = newCompany(stock.id);
        company.fullName = "dao-test-full-name";
        dao.saveCompany(company);
        assertTrue(company.id > 0L, "saveCompany must generate a Snowflake id");
        final StockCompany found;
        found = dao.findCompany(stock.id);
        assertNotNull(found, "findCompany must return the inserted profile");
        assertTrue("dao-test-full-name".equals(found.fullName));
    }

    @Test
    public void findCompanyMissing(@Autowired StockDao stockDao,
                                   @Autowired StockCompanyDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final StockCompany missing;
        missing = dao.findCompany(stock.id);
        assertNull(missing, "findCompany must return null when no profile exists");
    }

    @Test
    public void queryStocksWithCompanyNullFields(@Autowired StockDao stockDao,
                                                 @Autowired StockCompanyDao dao) {
        final Stock incomplete;
        incomplete = newStock(uniqueCode());
        stockDao.saveStock(incomplete);
        dao.saveCompany(newCompany(incomplete.id));
        final Stock complete;
        complete = newStock(uniqueCode());
        stockDao.saveStock(complete);
        final StockCompany company;
        company = newCompany(complete.id);
        company.fullName = "complete";
        company.listingDate = java.time.LocalDate.of(2020, 1, 2);
        dao.saveCompany(company);
        final List<Stock> stocks;
        stocks = dao.queryStocksWithCompanyNullFields();
        final boolean containsIncomplete;
        containsIncomplete = stocks.stream().anyMatch(item -> item.id == incomplete.id);
        final boolean containsComplete;
        containsComplete = stocks.stream().anyMatch(item -> item.id == complete.id);
        assertTrue(containsIncomplete, "profile missing key fields must be listed");
        assertFalse(containsComplete, "complete profile must not be listed");
    }

    @Test
    public void queryStocksMissing(@Autowired StockDao stockDao,
                                   @Autowired StockCompanyDao dao) {
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        dao.saveCompany(newCompany(covered.id));
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final List<Stock> stocks;
        stocks = dao.queryStocksMissing();
        final boolean containsMissing;
        containsMissing = stocks.stream().anyMatch(item -> item.id == missing.id);
        final boolean containsCovered;
        containsCovered = stocks.stream().anyMatch(item -> item.id == covered.id);
        assertTrue(containsMissing, "stock without profile must be listed");
        assertFalse(containsCovered, "stock with profile must not be listed");
    }

    @Test
    public void countCoveredStocks(@Autowired StockDao stockDao,
                                   @Autowired StockCompanyDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        dao.saveCompany(newCompany(stock.id));
        assertTrue(dao.countCoveredStocks() >= 1L, "covered stock count must include the fixture");
    }

    @Test
    public void querySampleMissingStockCodes(@Autowired StockDao stockDao,
                                             @Autowired StockCompanyDao dao) {
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        dao.saveCompany(newCompany(covered.id));
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final List<String> codes;
        codes = dao.querySampleMissingStockCodes(5);
        assertFalse(codes.isEmpty(), "at least one stock is missing a profile");
        assertTrue(codes.size() <= 5, "query must honour the limit");
        assertFalse(codes.contains(covered.code), "covered stock code must not be sampled");
    }

    @Test
    public void deleteByStocks(@Autowired StockDao stockDao,
                               @Autowired StockCompanyDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        dao.saveCompany(newCompany(stock.id));
        dao.deleteByStocks(List.of(stock.id));
        final StockCompany deleted;
        deleted = dao.findCompany(stock.id);
        assertNull(deleted, "deleteByStocks must remove the profile");
    }

    private static StockCompany newCompany(long stockId) {
        final StockCompany company;
        company = new StockCompany();
        company.stockId = stockId;
        company.source = "TEST";
        return company;
    }

}
