package io.zoro.stock.dao;

import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.StockDelisted;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/// Integration tests for {@link StockDelistedDao}.
public class StockDelistedDaoTests extends AbstractDaoTests {

    @Test
    public void batchSaveWithOnConflictIgnore(@Autowired StockDelistedDao dao) {
        final String code;
        code = uniqueCode();

        final StockDelisted first;
        first = newDelisted(code);
        final StockDelisted duplicate;
        duplicate = newDelisted(code);

        dao.batchSaveWithOnConflictDoNothing(List.of(first, duplicate));

        assertEquals(1L, dao.rowCount(StockDelisted.class),
                "unique (exchange, code) must keep only one delisted row");

        final StockDelisted found;
        found = dao.findAll(StockDelisted.class).stream()
                .filter(item -> code.equals(item.code))
                .findFirst()
                .orElse(null);
        assertNotNull(found);
        assertEquals(Exchange.SH, found.exchange);
    }

    private static StockDelisted newDelisted(String code) {
        final StockDelisted delisted;
        delisted = new StockDelisted();

        delisted.exchange = Exchange.SH;
        delisted.code = code;
        delisted.name = "delisted-test-" + code;
        delisted.listingDate = LocalDate.of(2000, 1, 1);
        delisted.delistingDate = LocalDate.of(2024, 1, 1);
        return delisted;
    }

}
