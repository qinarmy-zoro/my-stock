package io.zoro.stock.service;

/// Synchronizes the stock master data.
public interface StockSyncService extends BaseService {

    /// Insert missing stocks, then refresh suspension, delisting and stock status data.
    void syncAllStocks();

}
