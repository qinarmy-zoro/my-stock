package io.zoro.stock.service;

/// 同步股票主数据。
public interface StockSyncService extends BaseService {

    /// 插入缺失的股票，然后刷新停牌、退市和股票状态数据。
    void syncAllStocks();

}
