package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockDisclosureDao;
import io.zoro.stock.domain.StockDisclosure_;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

import static io.army.criteria.impl.SQLs.AS;
import static io.army.criteria.impl.SQLs.CONST_1;

/// {@link StockDisclosureDao} 的 Army 实现。
@Repository("stockDisclosureDao")
public class StockDisclosureDaoImpl extends ArmyBaseDao implements StockDisclosureDao {

    public StockDisclosureDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public @Nullable LocalDate queryLatestAnnouncementDate(long stockId) {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockDisclosure_.announcementDate)
                .from(StockDisclosure_.T, AS, "t")
                .where(StockDisclosure_.stockId.equal(SQLs::literal, stockId))
                .orderBy(StockDisclosure_.announcementDate.desc())
                .limit(CONST_1)
                .asQuery();

        return session().queryOne(stmt, LocalDate.class);
    }

}
