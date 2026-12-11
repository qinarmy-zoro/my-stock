package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.impl.SQLs;
import io.army.mapping.LocalDateType;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockCandleDao;
import io.zoro.stock.domain.StockCandle_;
import io.zoro.stock.domain.StockDelisted_;
import io.zoro.stock.domain.StockSuspension_;
import io.zoro.stock.domain.Stock_;
import io.zoro.stock.support.CandleDateRange;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

import static io.army.criteria.impl.SQLs.*;

/// {@link StockCandleDao} 的 Army 实现。
@Repository("stockCandleDao")
public class StockCandleDaoImpl extends ArmyBaseDao implements StockCandleDao {

    public StockCandleDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public @Nullable CandleDateRange querySyncRange(long stockId, LocalDate endDate) {

        final String maxDate = "maxDate", maxSuspend = "maxSuspend", nextDate = "nextDate", meet = "meet";
        final String deli = "deli";
        final String startDate = "startDate";

        final Select stmt;
        stmt = SQLs.query()
                .with(maxDate).as(ws -> ws.select(Stock_.id.as(StockCandle_.STOCK_ID))
                        .comma(cases()
                                .when(StockCandle_.date.isNull())
                                .then(Stock_.listingDate)
                                .elseValue(StockCandle_.date)
                                .end(StockCandle_.date.mappingType())
                                .as(StockCandle_.DATE)
                        )
                        .from(Stock_.T, AS, "t")
                        .leftJoin(StockCandle_.T, AS, "s").on(StockCandle_.stockId.equal(Stock_.id))
                        .where(Stock_.id.equal(SQLs::literal, stockId))
                        .orderBy(StockCandle_.date.desc())
                        .limit(CONST_1)
                        .asQuery()
                ).comma(maxSuspend).as(ws -> ws.select(StockSuspension_.stockId, StockSuspension_.suspendStartDate)
                        .comma(cases()
                                .when(StockSuspension_.resumeDate.isNotNull()
                                        .and(StockSuspension_.suspendEndDate.isNotNull())
                                        .and(StockSuspension_.resumeDate.less(StockSuspension_.suspendEndDate))
                                )
                                .then(StockSuspension_.resumeDate)
                                .elseValue(StockSuspension_.suspendEndDate)
                                .end(StockSuspension_.suspendEndDate.mappingType())
                                .as(StockSuspension_.SUSPEND_END_DATE)
                        )
                        .from(StockSuspension_.T, AS, "t")
                        .join(maxDate).on(refField(maxDate, StockCandle_.STOCK_ID).equal(StockSuspension_.stockId))
                        .where(StockSuspension_.suspendStartDate.greater(refField(maxDate, StockCandle_.DATE)))
                        .orderBy(StockSuspension_.suspendStartDate.desc())
                        .limit(CONST_1)
                        .asQuery()
                ).comma(nextDate).as(ws -> ws.select(s -> s.space(refField(maxDate, StockCandle_.STOCK_ID))
                                        .comma(StockCandle_.date)
                                )
                                .from(StockCandle_.T, AS, "t")
                                .crossJoin(maxDate)
                                .where(StockCandle_.date.greater(refField(maxDate, StockCandle_.DATE)))
                                .orderBy(StockCandle_.date)
                                .limit(CONST_1)
                                .asQuery()
                ).comma(meet).as(ws -> ws.select(s -> s.space(cases()
                                                .when(refField(deli, StockDelisted_.DELISTING_DATE).isNotNull()
                                                        .and(refField(nextDate, StockCandle_.DATE).isNotNull())
                                                        .and(refField(deli, StockDelisted_.DELISTING_DATE).lessEqual(refField(nextDate, StockCandle_.DATE)))
                                                )
                                                .then(SQLs.NULL)

                                                .when(refField(maxDate, StockCandle_.DATE).greaterEqual(literal(LocalDateType.INSTANCE, endDate)))
                                                .then(SQLs.NULL)

                                                .when(refField(nextDate, StockCandle_.DATE).isNull())
                                                .then(refField(maxDate, StockCandle_.DATE))

                                                .when(refField(maxSuspend, StockSuspension_.SUSPEND_START_DATE).isNull())
                                                .then(refField(nextDate, StockCandle_.DATE))

                                                .when(refField(nextDate, StockCandle_.DATE).less(refField(maxSuspend, StockSuspension_.SUSPEND_START_DATE)))
                                                .then(refField(nextDate, StockCandle_.DATE))

                                                .when(refField(maxSuspend, StockSuspension_.SUSPEND_END_DATE).isNull())
                                                .then(SQLs.NULL)

                                                .when(refField(nextDate, StockCandle_.DATE)
                                                        .between(refField(maxSuspend, StockSuspension_.SUSPEND_START_DATE), AND, refField(maxSuspend, StockSuspension_.SUSPEND_END_DATE))
                                                )
                                                .then(SQLs.NULL)

                                                .elseValue(refField(nextDate, StockCandle_.DATE))
                                                .end(StockCandle_.date.mappingType())
                                                .as(startDate)
                                        ).comma(refField(maxDate, StockCandle_.STOCK_ID))
                                )
                                .from(maxDate)
                                .leftJoin(LATERAL, SQLs.subQuery()
                                        .select(Stock_.id.as(StockCandle_.STOCK_ID), StockDelisted_.delistingDate)
                                        .from(StockDelisted_.T, AS, "t")
                                        .join(Stock_.T, AS, "s").on(Stock_.exchange.equal(StockDelisted_.exchange).and(Stock_.code.equal(StockDelisted_.code)))
                                        .where(Stock_.id.equal(refField(maxDate, StockCandle_.STOCK_ID)))
                                        .limit(CONST_1)
                                        .asQuery()
                                ).as(deli).on(refField(deli, StockCandle_.STOCK_ID).equal(refField(maxDate, StockCandle_.STOCK_ID)))
                                .leftJoin(maxSuspend).on(refField(maxSuspend, StockSuspension_.STOCK_ID).equal(refField(maxDate, StockCandle_.STOCK_ID)))
                                .leftJoin(nextDate).on(refField(nextDate, StockSuspension_.STOCK_ID).equal(refField(maxDate, StockCandle_.STOCK_ID)))
                                .asQuery()
                ).space()
                .select(s -> s.space(refField(meet, startDate))
                        .comma(literal(LocalDateType.INSTANCE, endDate).as("endDate"))
                )
                .from(meet)
                .where(refField(meet, startDate).isNotNull())
                .limit(CONST_1)
                .asQuery();

        return session().queryOne(stmt, CandleDateRange.class);
    }


    @Nullable
    @Override
    public LocalDate lastTradeDate() {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockCandle_.date)
                .from(StockCandle_.T, AS, "t")
                .orderBy(StockCandle_.date.desc())
                .limit(CONST_1)
                .asQuery();
        return this.session().queryOne(stmt, LocalDate.class);
    }
}
