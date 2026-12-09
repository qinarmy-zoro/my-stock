package io.zoro.stock.dao;

import io.zoro.stock.domain.Stock;

import java.util.List;
import java.util.Set;

/// Persistence and coverage queries on the `stock_capital_holding` table.
public interface StockCapitalHoldingDao extends BaseDao {

    Set<String> queryHoldingKeys(long stockId);

    /// Stocks that have no holding row.
    ///
    List<Stock> queryStocksMissing();

    long countCoveredStocks();

    List<String> querySampleMissingStockCodes(int limit);

}
