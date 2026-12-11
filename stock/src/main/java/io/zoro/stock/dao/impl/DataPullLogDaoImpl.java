package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.DataPullLogDao;
import io.zoro.stock.domain.DataPullLog_;
import io.zoro.stock.domain.PullType;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

import static io.army.criteria.impl.SQLs.AS;

@Repository("dataPullLogDao")
public class DataPullLogDaoImpl extends ArmyBaseDao implements DataPullLogDao {

    public DataPullLogDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public boolean existsPullLog(LocalDate date, PullType pullType) {
        final Select stmt;
        stmt = SQLs.query()
                .select(DataPullLog_.id)
                .from(DataPullLog_.T, AS, "t")
                .where(DataPullLog_.date.equal(SQLs::literal, date))
                .and(DataPullLog_.pullType.equal(SQLs::literal, pullType))
                .asQuery();
        return session().queryOne(stmt, Object.class) != null;
    }


}
