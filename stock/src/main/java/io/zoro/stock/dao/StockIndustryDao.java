package io.zoro.stock.dao;

import io.zoro.stock.domain.StockIndustry;

import java.util.List;

/// Persistence operations on the `stock_industry` table.
public interface StockIndustryDao extends BaseDao {

    List<StockIndustry> queryAllIndustries();

    void saveIndustry(StockIndustry industry);

}
