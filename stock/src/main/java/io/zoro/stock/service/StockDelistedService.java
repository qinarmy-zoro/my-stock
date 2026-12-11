package io.zoro.stock.service;

import io.zoro.stock.domain.StockDelisted;

import java.util.List;

/// 拉取并持久化退市股票快照的 Service。
public interface StockDelistedService extends BaseService {

    /// 拉取各交易所的退市列表，以 `ON CONFLICT DO NOTHING` 插入新的 `(exchange, code)` 行，
    /// 并返回拉取到的快照。
    List<StockDelisted> syncDelistedStocks();

}
