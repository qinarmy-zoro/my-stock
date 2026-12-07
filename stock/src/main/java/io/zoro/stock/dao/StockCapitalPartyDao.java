package io.zoro.stock.dao;

import io.zoro.stock.domain.StockCapitalParty;
import org.jspecify.annotations.Nullable;

/// Persistence operations on the `stock_capital_party` table.
public interface StockCapitalPartyDao extends BaseDao {

    @Nullable StockCapitalParty findCapitalParty(String name);

}
