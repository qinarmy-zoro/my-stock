package io.zoro.stock.dao;

import io.zoro.stock.domain.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/// Integration tests for {@link StockCapitalHoldingDao}.
public class StockCapitalHoldingDaoTests extends AbstractDaoTests {

    @Test
    public void saveHoldingsAndQueryHoldingKeys(@Autowired StockDao stockDao,
                                                @Autowired StockCapitalPartyDao partyDao,
                                                @Autowired StockCapitalHoldingDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final StockCapitalParty party;
        party = newParty();
        partyDao.saveCapitalParty(party);
        final LocalDate reportDate;
        reportDate = LocalDate.of(2024, 12, 31);
        final StockCapitalHolding holding;
        holding = newHolding(stock.id, party.id, HoldingType.TOP10, reportDate);
        dao.saveHoldings(List.of(holding));
        final Set<String> expected;
        expected = Set.of(StockCapitalHoldingDao.holdingKey(party.id, HoldingType.TOP10, reportDate));
        final Set<String> actual;
        actual = dao.queryHoldingKeys(stock.id);
        assertEquals(expected, actual, "queryHoldingKeys must return every saved holding");
    }

    @Test
    public void queryStocksMissing(@Autowired StockDao stockDao,
                                   @Autowired StockCapitalPartyDao partyDao,
                                   @Autowired StockCapitalHoldingDao dao) {
        final StockCapitalParty party;
        party = newParty();
        partyDao.saveCapitalParty(party);
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        dao.saveHoldings(List.of(newHolding(covered.id, party.id, HoldingType.TOP10,
                LocalDate.of(2024, 12, 31))));
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final List<Stock> stocks;
        stocks = dao.queryStocksMissing();
        final boolean containsMissing;
        containsMissing = stocks.stream().anyMatch(item -> item.id == missing.id);
        final boolean containsCovered;
        containsCovered = stocks.stream().anyMatch(item -> item.id == covered.id);
        assertTrue(containsMissing, "stock without holdings must be listed");
        assertFalse(containsCovered, "stock with holdings must not be listed");
    }

    @Test
    public void countCoveredStocks(@Autowired StockDao stockDao,
                                   @Autowired StockCapitalPartyDao partyDao,
                                   @Autowired StockCapitalHoldingDao dao) {
        final StockCapitalParty party;
        party = newParty();
        partyDao.saveCapitalParty(party);
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        dao.saveHoldings(List.of(newHolding(stock.id, party.id, HoldingType.INSTITUTION,
                LocalDate.of(2024, 12, 31))));
        assertTrue(dao.countCoveredStocks() >= 1L, "covered stock count must include the fixture");
    }

    @Test
    public void querySampleMissingStockCodes(@Autowired StockDao stockDao,
                                             @Autowired StockCapitalPartyDao partyDao,
                                             @Autowired StockCapitalHoldingDao dao) {
        final StockCapitalParty party;
        party = newParty();
        partyDao.saveCapitalParty(party);
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        dao.saveHoldings(List.of(newHolding(covered.id, party.id, HoldingType.TOP10,
                LocalDate.of(2024, 12, 31))));
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final List<String> codes;
        codes = dao.querySampleMissingStockCodes(5);
        assertFalse(codes.isEmpty(), "at least one stock is missing holdings");
        assertTrue(codes.size() <= 5, "query must honour the limit");
        assertFalse(codes.contains(covered.code), "covered stock code must not be sampled");
    }

    private static StockCapitalParty newParty() {
        final StockCapitalParty party;
        party = new StockCapitalParty();
        party.name = "dao-test-party-" + uniqueCode();
        party.partyType = PartyType.INSTITUTION;
        party.source = "TEST";
        return party;
    }

    private static StockCapitalHolding newHolding(long stockId,
                                                  long capitalPartyId,
                                                  HoldingType holdingType,
                                                  LocalDate reportDate) {
        final StockCapitalHolding holding;
        holding = new StockCapitalHolding();
        holding.stockId = stockId;
        holding.capitalPartyId = capitalPartyId;
        holding.holdingType = holdingType;
        holding.reportDate = reportDate;
        holding.rankNo = 1;
        holding.holdShares = BigDecimal.valueOf(1000000.0000);
        holding.holdRatio = BigDecimal.valueOf(1.5000);
        holding.source = "TEST";
        return holding;
    }

}
