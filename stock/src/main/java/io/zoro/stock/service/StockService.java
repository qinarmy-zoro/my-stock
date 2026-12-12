package io.zoro.stock.service;

import io.zoro.stock.domain.Stock;

import java.util.List;
import java.util.Map;

/// 同步股票主数据。
public interface StockService extends BaseService {

    /// 插入缺失的股票，然后刷新停牌、退市和股票状态数据。
    void syncAllStocks();

    /// 查询需要同步数据的股票。
    ///
    /// 返回的 `Stock` 只填充以下字段：
    /// - `id`
    /// - `exchange`
    /// - `code`
    /// - `listingDate`
    ///
    /// `name`、`status` 等其它字段保持默认值，调用方不要依赖。
    List<Stock> queryStockForSyncData();

    /// 查询全部股票，按 `exchange|code` 建索引。
    Map<String, Stock> queryStockMap();

}
