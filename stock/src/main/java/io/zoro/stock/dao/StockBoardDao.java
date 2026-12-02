package io.zoro.stock.dao;

import io.zoro.stock.domain.StockBoard;

import java.util.List;

/// Persistence operations on the `stock_board` table.
public interface StockBoardDao extends BaseDao {

    List<StockBoard> queryAllBoards();

    void saveBoard(StockBoard board);

}
