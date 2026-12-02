package io.zoro.stock.dao;

import io.zoro.stock.domain.SegmentType;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockBusinessSegment;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/// Persistence and coverage queries on the `stock_business_segment` table.
public interface StockBusinessSegmentDao extends BaseDao {

    Set<String> querySegmentKeys(long stockId);

    void saveSegments(List<StockBusinessSegment> segments);

    /// Stocks that already carry business segment rows.
    List<Stock> queryStocksWithSegments();

    /// Build the unique key aligned with `uk_stock_business_segment`.
    static String segmentKey(LocalDate reportDate, SegmentType segmentType, String segmentName) {
        return reportDate + "|" + segmentType + "|" + segmentName;
    }

    /// Bulk delete business segment rows of the given stocks.
    void deleteByStocks(List<Long> stockIds);

}
