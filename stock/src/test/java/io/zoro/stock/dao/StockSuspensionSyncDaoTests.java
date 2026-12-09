package io.zoro.stock.dao;

import io.zoro.stock.domain.StockSuspensionSync;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/// Integration tests for {@link StockSuspensionSyncDao}.
public class StockSuspensionSyncDaoTests extends AbstractDaoTests {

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

        assertEquals(1L, dao.rowCount(StockSuspensionSync.class),
                "the sync log must keep exactly one row per date");
    }

}
