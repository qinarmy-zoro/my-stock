package io.zoro.stock.dao;

import io.zoro.stock.domain.AnnouncementStatus;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockAnnouncement;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Integration tests for {@link StockAnnouncementDao}.
public class StockAnnouncementDaoTests extends AbstractDaoTests {

    @Test
    public void saveAnnouncementAndQueryKeys(@Autowired StockDao stockDao,
                                             @Autowired StockAnnouncementDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final StockAnnouncement announcement;
        announcement = newAnnouncement(stock.id, "title-a", LocalDateTime.of(2024, 12, 31, 9, 30, 0));
        dao.saveAnnouncement(announcement);
        assertTrue(announcement.id > 0L, "saveAnnouncement must generate a Snowflake id");
        final boolean contains;
        contains = dao.queryAnnouncementKeys(stock.id).contains(announcement.announcementKey);
        assertTrue(contains, "queryAnnouncementKeys must return the inserted key");
    }

    @Test
    public void maxAnnouncementTime(@Autowired StockDao stockDao,
                                    @Autowired StockAnnouncementDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final LocalDateTime none;
        none = dao.maxAnnouncementTime(stock.id);
        assertNull(none, "maxAnnouncementTime must be null when no announcement exists");
        final LocalDateTime earlier;
        earlier = LocalDateTime.of(2024, 12, 30, 10, 0, 0);
        final LocalDateTime later;
        later = LocalDateTime.of(2024, 12, 31, 10, 0, 0);
        dao.saveAnnouncement(newAnnouncement(stock.id, "title-1", earlier));
        dao.saveAnnouncement(newAnnouncement(stock.id, "title-2", later));
        final LocalDateTime max;
        max = dao.maxAnnouncementTime(stock.id);
        assertEquals(later, max, "maxAnnouncementTime must return the latest publish time");
    }

    @Test
    public void queryAnnouncementsByStatus(@Autowired StockDao stockDao,
                                           @Autowired StockAnnouncementDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final StockAnnouncement announcement;
        announcement = newAnnouncement(stock.id, "title-a", LocalDateTime.of(2024, 12, 31, 9, 30, 0));
        dao.saveAnnouncement(announcement);
        final List<StockAnnouncement> list;
        list = dao.queryAnnouncementsByStatus(AnnouncementStatus.PENDING, 50);
        final boolean found;
        found = list.stream().anyMatch(item -> item.id == announcement.id);
        assertTrue(found, "queryAnnouncementsByStatus must contain the pending announcement");
    }

    @Test
    public void updateAnnouncementField(@Autowired StockDao stockDao,
                                        @Autowired StockAnnouncementDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final StockAnnouncement announcement;
        announcement = newAnnouncement(stock.id, "title-a", LocalDateTime.of(2024, 12, 31, 9, 30, 0));
        dao.saveAnnouncement(announcement);
        dao.updateAnnouncementField(announcement.id, "downloadStatus", AnnouncementStatus.FAILED);
        final List<StockAnnouncement> failed;
        failed = dao.queryAnnouncementsByStatus(AnnouncementStatus.FAILED, 50);
        final boolean updated;
        updated = failed.stream().anyMatch(item -> item.id == announcement.id);
        assertTrue(updated, "updateAnnouncementField must switch the download status");
    }

    @Test
    public void countAnnouncements(@Autowired StockDao stockDao,
                                   @Autowired StockAnnouncementDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        dao.saveAnnouncement(newAnnouncement(stock.id, "title-1", LocalDateTime.of(2024, 12, 30, 9, 0, 0)));
        dao.saveAnnouncement(newAnnouncement(stock.id, "title-2", LocalDateTime.of(2024, 12, 31, 9, 0, 0)));
        assertTrue(dao.countAnnouncements(AnnouncementStatus.PENDING) >= 2L,
                "countAnnouncements must include every inserted pending row");
    }

    @Test
    public void queryStocksMissing(@Autowired StockDao stockDao,
                                   @Autowired StockAnnouncementDao dao) {
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        dao.saveAnnouncement(newAnnouncement(covered.id, "title-a", LocalDateTime.of(2024, 12, 31, 9, 30, 0)));
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final List<Stock> stocks;
        stocks = dao.queryStocksMissing();
        final boolean containsMissing;
        containsMissing = stocks.stream().anyMatch(item -> item.id == missing.id);
        final boolean containsCovered;
        containsCovered = stocks.stream().anyMatch(item -> item.id == covered.id);
        assertTrue(containsMissing, "stock without announcements must be listed");
        assertFalse(containsCovered, "stock with announcements must not be listed");
    }

    @Test
    public void countCoveredStocks(@Autowired StockDao stockDao,
                                   @Autowired StockAnnouncementDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        dao.saveAnnouncement(newAnnouncement(stock.id, "title-a", LocalDateTime.of(2024, 12, 31, 9, 30, 0)));
        assertTrue(dao.countCoveredStocks() >= 1L, "covered stock count must include the fixture");
    }

    @Test
    public void querySampleMissingStockCodes(@Autowired StockDao stockDao,
                                             @Autowired StockAnnouncementDao dao) {
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        dao.saveAnnouncement(newAnnouncement(covered.id, "title-a", LocalDateTime.of(2024, 12, 31, 9, 30, 0)));
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final List<String> codes;
        codes = dao.querySampleMissingStockCodes(5);
        assertFalse(codes.isEmpty(), "at least one stock is missing announcements");
        assertTrue(codes.size() <= 5, "query must honour the limit");
        assertFalse(codes.contains(covered.code), "covered stock code must not be sampled");
    }

    private static StockAnnouncement newAnnouncement(long stockId,
                                                     String title,
                                                     LocalDateTime publishTime) {
        final StockAnnouncement announcement;
        announcement = new StockAnnouncement();
        announcement.stockId = stockId;
        announcement.title = title;
        announcement.publishTime = publishTime;
        announcement.announcementKey = "dao-test-" + uniqueCode();
        announcement.downloadStatus = AnnouncementStatus.PENDING;
        announcement.source = "TEST";
        return announcement;
    }

}
