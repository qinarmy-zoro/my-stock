package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockBoardDao;
import io.zoro.stock.domain.StockBoard;
import io.zoro.stock.domain.StockBoard_;
import org.springframework.stereotype.Repository;

import java.util.List;

import static io.army.criteria.impl.SQLs.AS;

/// Army-backed implementation of {@link StockBoardDao}.
@Repository("stockBoardDao")
public class StockBoardDaoImpl extends ArmyBaseDao implements StockBoardDao {

    public StockBoardDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public List<StockBoard> queryAllBoards() {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockBoard_.T)
                .from(StockBoard_.T, AS, "t")
                .asQuery();
        return session().queryObjectList(stmt, StockBoard::new);
    }

    @Override
    public void saveBoard(StockBoard board) {
        session().save(board);
    }

}
