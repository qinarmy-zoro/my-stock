package io.zoro.stock.dao;

import io.zoro.stock.domain.StockSuspension;

import java.time.LocalDate;
import java.util.List;

/// 停复牌记录持久化 DAO。
///
/// 实体带有瞬态的 `code` / `exchange` 字段；本 DAO 在插入时用标量子查询解析
/// `stock_id`，因此调用方无需先查询 stock 表。
public interface StockSuspensionDao extends BaseDao {


    /// 插入停牌记录，通过子查询从 `(exchange, code)` 解析 `stock_id`，
    /// 并跳过重复的唯一键。
    ///
    /// @param list 带有瞬态 `code` / `exchange` 的记录
    void batchSaveOrUpdateSuspensions(List<StockSuspension> list);

    /// 在 `date` 当天仍处于停牌状态的股票 id（未复牌，或复牌/结束日期在未来）。
    List<Long> queryActiveStockIds(LocalDate date);

}
