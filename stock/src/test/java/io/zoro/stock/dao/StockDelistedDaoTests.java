package io.zoro.stock.dao;

import io.zoro.stock.StockApp;
import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.StockDelisted;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// {@link StockDelistedDao} 集成测试。
@SpringBootTest(classes = StockApp.class,
        useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
@Transactional
@Rollback
public class StockDelistedDaoTests extends DaoTestSupport {

    @Test
    public void batchSaveWithOnConflictIgnore(@Autowired StockDelistedDao dao) {
        final String code;
        code = uniqueCode();

        final StockDelisted first;
        first = newDelisted(code);
        final StockDelisted duplicate;
        duplicate = newDelisted(code);

        dao.batchSaveWithOnConflictDoNothing(List.of(first, duplicate));

        final List<StockDelisted> rows;
        rows = dao.findAll(StockDelisted.class).stream()
                .filter(item -> code.equals(item.code))
                .toList();
        assertEquals(1, rows.size(), "unique (exchange, code) must keep only one delisted row");

        final StockDelisted found;
        found = rows.getFirst();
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
