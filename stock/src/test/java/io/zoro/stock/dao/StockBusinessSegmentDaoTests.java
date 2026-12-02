package io.zoro.stock.dao;

import io.zoro.stock.domain.SegmentType;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockBusinessSegment;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/// Integration tests for {@link StockBusinessSegmentDao}.
public class StockBusinessSegmentDaoTests extends AbstractDaoTests {

    @Test
    public void saveSegmentsAndQuerySegmentKeys(@Autowired StockDao stockDao,
                                                @Autowired StockBusinessSegmentDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final LocalDate reportDate;
        reportDate = LocalDate.of(2024, 12, 31);
        final StockBusinessSegment product;
        product = newSegment(stock.id, reportDate, SegmentType.PRODUCT, "白酒");
        final StockBusinessSegment region;
        region = newSegment(stock.id, reportDate, SegmentType.REGION, "华东");
        dao.saveSegments(List.of(product, region));
        final Set<String> expected;
        expected = Set.of(
                StockBusinessSegmentDao.segmentKey(reportDate, SegmentType.PRODUCT, "白酒"),
                StockBusinessSegmentDao.segmentKey(reportDate, SegmentType.REGION, "华东"));
        final Set<String> actual;
        actual = dao.querySegmentKeys(stock.id);
        assertEquals(expected, actual, "querySegmentKeys must return every saved segment");
    }

    @Test
    public void queryStocksWithSegments(@Autowired StockDao stockDao,
                                        @Autowired StockBusinessSegmentDao dao) {
        final Stock covered;
        covered = newStock(uniqueCode());
        stockDao.saveStock(covered);
        final LocalDate reportDate;
        reportDate = LocalDate.of(2024, 12, 31);
        dao.saveSegments(List.of(newSegment(covered.id, reportDate, SegmentType.PRODUCT, "白酒")));
        final Stock missing;
        missing = newStock(uniqueCode());
        stockDao.saveStock(missing);
        final List<Stock> stocks;
        stocks = dao.queryStocksWithSegments();
        final boolean containsCovered;
        containsCovered = stocks.stream().anyMatch(item -> item.id == covered.id);
        final boolean containsMissing;
        containsMissing = stocks.stream().anyMatch(item -> item.id == missing.id);
        assertTrue(containsCovered, "stock with segments must be listed");
        assertFalse(containsMissing, "stock without segments must not be listed");
    }

    @Test
    public void deleteByStocks(@Autowired StockDao stockDao,
                               @Autowired StockBusinessSegmentDao dao) {
        final Stock stock;
        stock = newStock(uniqueCode());
        stockDao.saveStock(stock);
        final LocalDate reportDate;
        reportDate = LocalDate.of(2024, 12, 31);
        dao.saveSegments(List.of(newSegment(stock.id, reportDate, SegmentType.PRODUCT, "白酒")));
        dao.deleteByStocks(List.of(stock.id));
        final Set<String> keys;
        keys = dao.querySegmentKeys(stock.id);
        assertTrue(keys.isEmpty(), "deleteByStocks must remove every segment of the stock");
    }

    private static StockBusinessSegment newSegment(long stockId,
                                                   LocalDate reportDate,
                                                   SegmentType segmentType,
                                                   String segmentName) {
        final StockBusinessSegment segment;
        segment = new StockBusinessSegment();
        segment.stockId = stockId;
        segment.reportDate = reportDate;
        segment.segmentType = segmentType;
        segment.segmentName = segmentName;
        segment.revenue = BigDecimal.valueOf(1000.00);
        segment.revenueRatio = BigDecimal.valueOf(60.0000);
        segment.source = "TEST";
        return segment;
    }

}
