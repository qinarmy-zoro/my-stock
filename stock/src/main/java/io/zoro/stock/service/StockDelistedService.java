package io.zoro.stock.service;

import io.zoro.stock.domain.StockDelisted;

import java.util.List;

/// Service for pulling and persisting the delisted-stock snapshot.
public interface StockDelistedService extends BaseService {

    /// Fetch the exchange delisted lists, insert new `(exchange, code)` rows with
    /// `ON CONFLICT DO NOTHING`, and return the fetched snapshot.
    List<StockDelisted> syncDelistedStocks();

}
