package io.zoro.stock.dao;

import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockCompany;
import org.jspecify.annotations.Nullable;

import java.util.List;

/// Persistence and coverage queries on the `stock_company` table.
public interface StockCompanyDao extends BaseDao {

    @Nullable StockCompany findCompany(long stockId);

    /// Stocks whose company profile is missing a key field.
    ///
    List<Stock> queryStocksWithCompanyNullFields();

    /// Stocks that have no company profile row.
    ///
    List<Stock> queryStocksMissing();

    long countCoveredStocks();

    List<String> querySampleMissingStockCodes(int limit);

    /// Bulk delete company profiles of the given stocks.
    ///
    void deleteByStocks(List<Long> stockIds);

}
