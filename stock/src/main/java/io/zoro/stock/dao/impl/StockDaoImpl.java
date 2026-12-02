package io.zoro.stock.dao.impl;

import io.army.criteria.LiteralMode;
import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockDao;
import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.Stock_;
import org.springframework.stereotype.Repository;

import java.util.List;

import static io.army.criteria.impl.SQLs.AS;

/// Army-backed implementation of {@link StockDao}.
@Repository("stockDao")
public class StockDaoImpl extends ArmyBaseDao implements StockDao {

    public StockDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public List<Stock> queryAllStocks() {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, Stock_.T)
                .from(Stock_.T, AS, "t")
                .orderBy(Stock_.id)
                .asQuery();
        return session().queryObjectList(stmt, Stock::new);
    }

    @Override
    public Stock findStock(Exchange exchange, String code) {
        final Select stmt = SQLs.query()
                .select("t", SQLs.PERIOD, Stock_.T)
                .from(Stock_.T, AS, "t")
                .where(Stock_.exchange.equal(SQLs::literal, exchange))
                .and(Stock_.code.equal(SQLs::literal, code))
                .asQuery();
        return session().queryOne(stmt, Stock.class);
    }

    @Override
    public void saveStock(Stock stock) {
        session().save(stock, LiteralMode.PREFERENCE);
    }

    @Override
    public List<Stock> queryStocksMissingIssuePrice() {
        final Select stmt = SQLs.query()
                .select(Stock_.id, Stock_.exchange, Stock_.code, Stock_.name)
                .from(Stock_.T, AS, "t")
                .where(Stock_.issuePrice.isNull())
                .orderBy(Stock_.id)
                .asQuery();
        return session().queryObjectList(stmt, Stock::new);
    }

}
