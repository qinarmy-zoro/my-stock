package io.zoro.stock.dao;

import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockBusiness;
import org.jspecify.annotations.Nullable;

import java.util.List;

/// Persistence and coverage queries on the `stock_business` table.
public interface StockBusinessDao extends BaseDao {

    @Nullable StockBusiness findBusiness(long stockId);

    /// Stocks that already carry a business intro row.
    ///
    List<Stock> queryStocksWithBusinessData();

    /// Stocks that have no business intro row.
    ///
    List<Stock> queryStocksMissing();

    long countCoveredStocks();

    List<String> querySampleMissingStockCodes(int limit);

    /// Bulk delete business intro rows of the given stocks.
    ///
    void deleteByStocks(List<Long> stockIds);

}
