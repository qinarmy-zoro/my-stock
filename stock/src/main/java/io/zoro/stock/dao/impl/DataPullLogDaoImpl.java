package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.DataPullLogDao;
import io.zoro.stock.domain.DataPullLog_;
import io.zoro.stock.domain.PullType;
import io.zoro.stock.support.DateUtils;
import org.springframework.stereotype.Repository;

import java.time.DayOfWeek;
import java.time.LocalDate;

import static io.army.criteria.impl.SQLs.AS;
import static io.army.criteria.impl.SQLs.CONST_1;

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
                .limit(CONST_1)
                .asQuery();
        return session().queryOne(stmt, Object.class) != null;
    }

    @Override
    public boolean notNeedPull(final LocalDate date, PullType pullType) {
        final Select stmt;
        stmt = SQLs.query()
                .select(DataPullLog_.date)
                .from(DataPullLog_.T, AS, "t")
                .where(DataPullLog_.date.lessEqual(SQLs::literal, date))
                .and(DataPullLog_.pullType.equal(SQLs::literal, pullType))
                .orderBy(DataPullLog_.date.desc())
                .limit(CONST_1)
                .asQuery();

        final LocalDate lastPullDate;
        lastPullDate = session().queryOne(stmt, LocalDate.class);

        final boolean notNeed;

        if (lastPullDate == null) {
            notNeed = false;
        } else if (lastPullDate.equals(date)) {
            notNeed = true;
        } else if (!DateUtils.isWeekend(date)) {
            notNeed = false;
        } else {
            notNeed = lastPullDate.equals(date.minusDays(1))
                    || lastPullDate.getDayOfWeek() == DayOfWeek.FRIDAY;
        }

        return notNeed;
    }

}
