package io.zoro.stock.dao;

import io.zoro.stock.domain.StockDelisted;

import java.util.List;

/// 退市股票快照表的 DAO。
public interface StockDelistedDao extends BaseDao {

    void batchSaveOrUpdateDelisted(List<StockDelisted> list);

}
