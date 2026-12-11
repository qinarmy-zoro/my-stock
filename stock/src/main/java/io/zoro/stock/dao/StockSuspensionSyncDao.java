package io.zoro.stock.dao;

import io.zoro.stock.domain.StockSuspensionSync;
import org.jspecify.annotations.Nullable;

/// 停复牌同步日期表的 DAO。
public interface StockSuspensionSyncDao extends BaseDao {

    /// 最近一次成功同步的日期；尚无任何日期完成时返回 `null`。
    @Nullable StockSuspensionSync findLatest();

}
