package io.zoro.stock.dao;

import io.zoro.stock.domain.PartyType;
import io.zoro.stock.domain.StockCapitalParty;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Integration tests for {@link StockCapitalPartyDao}.
public class StockCapitalPartyDaoTests extends AbstractDaoTests {

    @Test
    public void saveCapitalParty(@Autowired StockCapitalPartyDao dao) {
        final StockCapitalParty party;
        party = newParty();
        dao.saveCapitalParty(party);
        assertTrue(party.id > 0L, "saveCapitalParty must generate a Snowflake id");
    }

    @Test
    public void findCapitalParty(@Autowired StockCapitalPartyDao dao) {
        final StockCapitalParty party;
        party = newParty();
        dao.saveCapitalParty(party);
        final StockCapitalParty found;
        found = dao.findCapitalParty(party.name);
        assertNotNull(found, "findCapitalParty must return the inserted party");
        assertTrue(party.id == found.id);
        final StockCapitalParty missing;
        missing = dao.findCapitalParty("dao-test-missing-" + uniqueCode());
        assertNull(missing, "findCapitalParty must return null for an unknown name");
    }

    @Test
    public void queryAllCapitalParties(@Autowired StockCapitalPartyDao dao) {
        final StockCapitalParty party;
        party = newParty();
        dao.saveCapitalParty(party);
        final List<StockCapitalParty> parties;
        parties = dao.queryAllCapitalParties();
        final boolean found;
        found = parties.stream().anyMatch(item -> item.id == party.id);
        assertTrue(found, "queryAllCapitalParties must contain the inserted party");
    }

    private static StockCapitalParty newParty() {
        final StockCapitalParty party;
        party = new StockCapitalParty();
        party.name = "dao-test-party-" + uniqueCode();
        party.partyType = PartyType.INSTITUTION;
        party.source = "TEST";
        return party;
    }

}
