package io.zoro.stock.dao;

import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.Stock;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/// Persistence operations on the `stock` table.
public interface StockDao extends BaseDao {

    @Nullable Stock findStock(Exchange exchange, String code);

    /// All stocks keyed by {@link io.zoro.stock.support.StockKeys#stockKey}.
    Map<String, Stock> queryStockMap();

    /// Apply delisting status and delisting date from the synchronized
    /// `stock_delisted` snapshot.
    long updateDelistedStatus();

    /// Apply suspension state transitions directly from `stock_suspension`:
    /// `NORMAL` + currently suspended -> `STOPT`;
    /// `STOPT` + already resumed -> `NORMAL`.
    long updateSuspensionStatus();

    /// Stocks whose `issue_price` has not been backfilled yet.
    ///
    List<Stock> queryStocksMissingIssuePrice();

}
