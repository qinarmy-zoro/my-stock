package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockSuspensionSyncDao;
import io.zoro.stock.domain.StockSuspensionSync;
import io.zoro.stock.domain.StockSuspensionSync_;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import static io.army.criteria.impl.SQLs.AS;

/// Army-backed implementation of {@link StockSuspensionSyncDao}.
@Repository("stockSuspensionSyncDao")
public class StockSuspensionSyncDaoImpl extends ArmyBaseDao implements StockSuspensionSyncDao {

    public StockSuspensionSyncDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public @Nullable StockSuspensionSync findLatest() {
        final Select stmt;
        stmt = SQLs.query()
                .select("t", SQLs.PERIOD, StockSuspensionSync_.T)
                .from(StockSuspensionSync_.T, AS, "t")
                .orderBy(StockSuspensionSync_.id.desc())
                .limit(SQLs::literal, 1)
                .asQuery();

        return session().queryOne(stmt, StockSuspensionSync.class);
    }

}
