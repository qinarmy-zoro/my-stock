package io.zoro.stock.dao;

import io.zoro.stock.domain.StockSuspension;
import io.zoro.stock.domain.SuspensionSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/// Integration tests for {@link StockSuspensionDao}.
public class StockSuspensionDaoTests extends AbstractDaoTests {

    @Test
    public void batchSaveWithOnConflictIgnoreSkipsDuplicate(@Autowired StockSuspensionDao dao) {
        final String code;
        code = uniqueCode();

        final StockSuspension first;
        first = newSuspension(code, "first");
        final StockSuspension duplicate;
        duplicate = newSuspension(code, "duplicate");
        dao.batchSaveWithOnConflictIgnore(List.of(first, duplicate));

        final List<StockSuspension> rows;
        rows = dao.findAll(StockSuspension.class).stream()
                .filter(item -> code.equals(item.code))
                .toList();
        assertEquals(1, rows.size(), "the unique key must keep only one row");
        assertEquals("first", rows.getFirst().name, "the existing row must not be overwritten");
    }

    private static StockSuspension newSuspension(String code, String name) {
        final StockSuspension suspension;
        suspension = new StockSuspension();

        suspension.source = SuspensionSource.EASTMONEY;
        suspension.code = code;
        suspension.name = name;
        suspension.suspendStartDate = LocalDate.of(2024, 1, 2);
        return suspension;
    }

}
