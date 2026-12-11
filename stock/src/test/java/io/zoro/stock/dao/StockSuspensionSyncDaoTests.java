package io.zoro.stock.dao;

import io.zoro.stock.StockApp;
import io.zoro.stock.domain.StockSuspensionSync;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/// {@link StockSuspensionSyncDao} 集成测试。
@SpringBootTest(classes = StockApp.class,
        useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
@Transactional
@Rollback
public class StockSuspensionSyncDaoTests extends DaoTestSupport {

    @Test
    public void saveAndFindLatest(@Autowired StockSuspensionSyncDao dao) {
        final LocalDate date;
        date = LocalDate.of(2099, 1, 1);

        final StockSuspensionSync sync;
        sync = new StockSuspensionSync();
        sync.id = date;
        dao.save(sync);

        final StockSuspensionSync latest;
        latest = dao.findLatest();
        assertNotNull(latest, "findLatest must return the saved date");
        assertEquals(date, latest.id);

        final StockSuspensionSync duplicate;
        duplicate = new StockSuspensionSync();
        duplicate.id = date;
        dao.batchSaveWithOnConflictDoNothing(List.of(duplicate));

        final List<StockSuspensionSync> rows;
        rows = dao.findAll(StockSuspensionSync.class).stream()
                .filter(item -> date.equals(item.id))
                .toList();
        assertEquals(1, rows.size(), "the sync log must keep exactly one row per date");
    }

}
