package io.zoro.stock.dao;

import io.zoro.stock.domain.Stock;

import java.util.List;
import java.util.Set;

/// Persistence and coverage queries on the `stock_business_segment` table.
public interface StockBusinessSegmentDao extends BaseDao {

    Set<String> querySegmentKeys(long stockId);

    /// Stocks that already carry business segment rows.
    ///
    List<Stock> queryStocksWithSegments();

    /// Bulk delete business segment rows of the given stocks.
    ///
    void deleteByStocks(List<Long> stockIds);

}
