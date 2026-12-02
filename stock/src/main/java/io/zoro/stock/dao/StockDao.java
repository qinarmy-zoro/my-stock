package io.zoro.stock.dao;

import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.Stock;

import java.util.List;

/// Persistence operations on the `stock` table.
public interface StockDao extends BaseDao {

    List<Stock> queryAllStocks();

    Stock findStock(Exchange exchange, String code);

    void saveStock(Stock stock);

    /// Stocks whose `issue_price` has not been backfilled yet.
    List<Stock> queryStocksMissingIssuePrice();

}
