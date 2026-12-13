package io.zoro.stock.dao;

import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.Stock;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;

/// `stock` 表的持久化操作。
public interface StockDao extends BaseDao {

    @Nullable Stock findStock(Exchange exchange, String code);

    /// 所有股票，以 {@link io.zoro.stock.support.StockKeys#stockKey} 作为键。
    Map<String, Stock> queryStockMap();


    long updateNormalStatus();

    /// 按已同步的 `stock_delisted` 快照应用退市状态和退市日期。
    long updateDelistedStatus();

    /// 直接从 `stock_suspension` 应用停牌状态迁移：
    /// `NORMAL` + 当前停牌 -> `STOPT`；
    /// `STOPT` + 已复牌 -> `NORMAL`。
    long updateSuspensionStatus();

    /// 查询需要同步数据的股票。
    ///
    /// 只填充以下字段：
    /// - `id`
    /// - `exchange`
    /// - `code`
    /// - `listingDate`
    List<Stock> queryStockForSyncData();

    /// `issue_price` 尚未回填的股票。
    ///
    List<Stock> queryStocksMissingIssuePrice();


}
