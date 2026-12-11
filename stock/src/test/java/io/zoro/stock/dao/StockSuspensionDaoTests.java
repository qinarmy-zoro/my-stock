package io.zoro.stock.dao;

import io.zoro.stock.StockApp;
import io.zoro.stock.domain.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/// {@link StockSuspensionDao} 集成测试。
@SpringBootTest(classes = StockApp.class,
        useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
@Transactional
@Rollback
public class StockSuspensionDaoTests extends DaoTestSupport {

    @Test
    public void batchSaveWithStockIdSubQuerySkipsDuplicate(@Autowired StockDao stockDao,
                                                           @Autowired StockSuspensionDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.save(stock);
        final Stock other;
        other = newStock(uniqueCode());
        stockDao.save(other);

        final StockSuspension first;
        first = newSuspension(stock.exchange, stock.code, "first");
        final StockSuspension second;
        second = newSuspension(other.exchange, other.code, "second");
        final StockSuspension duplicate;
        duplicate = newSuspension(stock.exchange, stock.code, "duplicate");
        dao.batchSaveOrUpdateSuspensions(List.of(first, second, duplicate));

        final List<StockSuspension> rows;
        rows = dao.findAll(StockSuspension.class).stream()
                .filter(item -> item.stockId == stock.id || item.stockId == other.id)
                .toList();
        assertEquals(2, rows.size(), "the unique key must keep only one row per stock");
        final boolean firstSaved;
        firstSaved = rows.stream().anyMatch(item -> item.stockId == stock.id
                && "first".equals(item.suspendReason));
        final boolean secondSaved;
        secondSaved = rows.stream().anyMatch(item -> item.stockId == other.id
                && "second".equals(item.suspendReason));
        assertTrue(firstSaved, "the first stock's row must keep its own stock_id");
        assertTrue(secondSaved, "the second stock's row must keep its own stock_id");

        final List<Long> activeIds;
        activeIds = dao.queryActiveStockIds(LocalDate.of(2024, 1, 2));
        assertTrue(activeIds.contains(stock.id), "open-ended suspension must be active");
        assertTrue(activeIds.contains(other.id), "open-ended suspension must be active");

        stockDao.updateSuspensionStatus();
        final Stock suspended;
        suspended = stockDao.findById(Stock.class, stock.id);
        assertTrue(suspended != null && suspended.status == StockStatus.STOPT,
                "active suspension must move a normal stock to STOPT");
    }

    private static StockSuspension newSuspension(Exchange exchange, String code, String reason) {
        final StockSuspension suspension;
        suspension = new StockSuspension();

        suspension.source = SuspensionSource.EASTMONEY;
        suspension.code = code;
        suspension.exchange = exchange;
        suspension.suspendReason = reason;
        suspension.suspendStartDate = LocalDate.of(2024, 1, 2);
        return suspension;
    }

}
