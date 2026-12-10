package io.zoro.stock.service;

/// 不复权日线服务。
public interface StockCandleService extends BaseService {

    /// 同步所有需要更新的股票的不复权日线。
    void syncCandles();

}
