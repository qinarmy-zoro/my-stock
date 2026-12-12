package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockDisclosurePullLogDao;
import io.zoro.stock.domain.StockDisclosurePullLog_;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

import static io.army.criteria.impl.SQLs.AS;
import static io.army.criteria.impl.SQLs.CONST_1;

/// {@link StockDisclosurePullLogDao} 的 Army 实现。
@Repository("stockDisclosurePullLogDao")
public class StockDisclosurePullLogDaoImpl extends ArmyBaseDao implements StockDisclosurePullLogDao {

    public StockDisclosurePullLogDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public boolean existsPullLog(long stockId) {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockDisclosurePullLog_.id)
                .from(StockDisclosurePullLog_.T, AS, "t")
                .where(StockDisclosurePullLog_.stockId.equal(SQLs::literal, stockId))
                .limit(CONST_1)
                .asQuery();
        return session().queryOne(stmt, Object.class) != null;
    }

    @Override
    public @Nullable LocalDate lastDateOfDate(long stockId, LocalDate date) {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockDisclosurePullLog_.date)
                .from(StockDisclosurePullLog_.T, AS, "t")
                .where(StockDisclosurePullLog_.stockId.equal(SQLs::literal, stockId))
                .and(StockDisclosurePullLog_.date.lessEqual(SQLs::literal, date))
                .orderBy(StockDisclosurePullLog_.date.desc())
                .limit(CONST_1)
                .asQuery();

        return session().queryOne(stmt, LocalDate.class);
    }

}
