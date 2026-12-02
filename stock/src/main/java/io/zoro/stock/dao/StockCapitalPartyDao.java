package io.zoro.stock.dao;

import io.zoro.stock.domain.StockCapitalParty;

import java.util.List;

/// Persistence operations on the `stock_capital_party` table.
public interface StockCapitalPartyDao extends BaseDao {

    StockCapitalParty findCapitalParty(String name);

    List<StockCapitalParty> queryAllCapitalParties();

    void saveCapitalParty(StockCapitalParty party);

}
