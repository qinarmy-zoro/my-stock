package io.zoro.stock.dao;

import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.StockBoard;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/// Integration tests for {@link StockBoardDao}.
public class StockBoardDaoTests extends AbstractDaoTests {

    @Test
    public void saveBoard(@Autowired StockBoardDao dao) {
        final StockBoard board;
        board = newBoard(uniqueCode());
        dao.saveBoard(board);
        assertTrue(board.id > 0L, "saveBoard must generate a Snowflake id");
    }

    @Test
    public void queryAllBoards(@Autowired StockBoardDao dao) {
        final StockBoard board;
        board = newBoard(uniqueCode());
        dao.saveBoard(board);
        final List<StockBoard> boards;
        boards = dao.queryAllBoards();
        final boolean found;
        found = boards.stream().anyMatch(item -> item.id == board.id);
        assertTrue(found, "queryAllBoards must contain the inserted board");
    }

    private static StockBoard newBoard(String code) {
        final StockBoard board;
        board = new StockBoard();
        board.exchange = Exchange.SH;
        board.code = code;
        board.name = "dao-test-" + code;
        board.source = "TEST";
        return board;
    }

}
