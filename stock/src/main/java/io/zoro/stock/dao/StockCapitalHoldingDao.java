package io.zoro.stock.dao;

import io.zoro.stock.domain.HoldingType;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockCapitalHolding;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/// Persistence and coverage queries on the `stock_capital_holding` table.
public interface StockCapitalHoldingDao extends BaseDao {

    Set<String> queryHoldingKeys(long stockId);

    void saveHoldings(List<StockCapitalHolding> holdings);

    /// Build the unique key aligned with `uk_stock_capital_holding`.
    static String holdingKey(long capitalPartyId, HoldingType holdingType, LocalDate reportDate) {
        return capitalPartyId + "|" + holdingType + "|" + reportDate;
    }

    /// Stocks that have no holding row.
    List<Stock> queryStocksMissing();

    long countCoveredStocks();

    List<String> querySampleMissingStockCodes(int limit);

}
