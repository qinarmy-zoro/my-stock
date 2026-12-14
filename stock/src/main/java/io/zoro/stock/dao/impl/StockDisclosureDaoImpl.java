package io.zoro.stock.dao.impl;

import io.army.criteria.Expression;
import io.army.criteria.Insert;
import io.army.criteria.LiteralMode;
import io.army.criteria.Select;
import io.army.criteria.impl.Postgres;
import io.army.criteria.impl.SQLs;
import io.army.mapping.LocalDateType;
import io.army.mapping.LongType;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockDisclosureDao;
import io.zoro.stock.domain.*;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

import static io.army.criteria.impl.Postgres.excluded;
import static io.army.criteria.impl.SQLs.*;

/// {@link StockDisclosureDao} 的 Army 实现。
@Repository("stockDisclosureDao")
public class StockDisclosureDaoImpl extends ArmyBaseDao implements StockDisclosureDao {

    public StockDisclosureDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public void saveDisclosure(StockDisclosure disclosure) {
        final Insert stmt;
        stmt = Postgres.singleInsert()
                .literalMode(LiteralMode.LITERAL)
                .insertInto(StockDisclosure_.T)
                .values(List.of(disclosure))
                .onConflict()
                .parens(s -> s.space(StockDisclosure_.stockId)
                        .comma(StockDisclosure_.fileHash)
                        .comma(StockDisclosure_.announcementDate)
                ).doUpdate()
                .set(StockDisclosure_.objectPath, excluded(StockDisclosure_.objectPath))
                .asInsert();

        session().update(stmt);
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

    @Override
    public @Nullable LocalDate queryStartDateForSync(long stockId, final LocalDate endDate) {
        final String minDate = "minDate", maxLog = "maxLog", deli = "deli", rs = "rs";
        final String ts = "ts";

        final Expression stockIdExp, endDateExp;
        stockIdExp = literal(LongType.INSTANCE, stockId);
        endDateExp = literal(LocalDateType.INSTANCE, endDate);

        final Select stmt;
        stmt = SQLs.query()
                .with(minDate).as(ws -> ws.select(s -> s.space(refField(ts, StockDisclosure_.STOCK_ID))
                                        .comma(cases()
                                                .when(refField(ts, StockDisclosure_.ANNOUNCEMENT_DATE).isNull())
                                                .then(Stock_.listingDate)

                                                .elseValue(refField(ts, StockDisclosure_.ANNOUNCEMENT_DATE))

                                                .end()
                                                .as(StockDisclosure_.ANNOUNCEMENT_DATE)
                                        )
                                )
                                .from(Stock_.T, AS, "t")
                                .leftJoin(SQLs.subQuery()
                                        .select(StockDisclosure_.stockId, StockDisclosure_.announcementDate)
                                        .from(StockDisclosure_.T, AS, "s")
                                        .where(StockDisclosure_.stockId.equal(stockIdExp))
                                        .and(StockDisclosure_.objectPath.isNotNull())
                                        .orderBy(StockDisclosure_.announcementDate.desc())
                                        .limit(CONST_1)
                                        .asQuery()
                                ).as(ts).on(refField(ts, StockDisclosure_.STOCK_ID).equal(Stock_.id))
                                .where(Stock_.id.equal(stockIdExp))
                                .and(Stock_.status.notEqual(SQLs::literal, StockStatus.UNKNOWN))
                                .limit(CONST_1)
                                .asQuery()
                ).comma(maxLog).as(ws -> ws.select(StockDisclosurePullLog_.stockId, StockDisclosurePullLog_.date)
                        .from(StockDisclosurePullLog_.T, AS, "t")
                        .where(StockDisclosurePullLog_.stockId.equal(stockIdExp))
                        .orderBy(StockDisclosurePullLog_.date.asc())
                        .limit(CONST_1)
                        .asQuery()
                ).comma(deli).as(ws -> ws.select(Stock_.id.as(StockDisclosure_.STOCK_ID), StockDelisted_.delistingDate)
                        .from(Stock_.T, AS, "t")
                        .join(StockDelisted_.T, AS, "d").on(StockDelisted_.exchange.equal(Stock_.exchange).and(StockDelisted_.code.equal(Stock_.code)))
                        .where(Stock_.id.equal(stockIdExp))
                        .limit(CONST_1)
                        .asQuery()
                ).comma(rs).as(ws -> ws.select(s -> s.space(cases()
                                                .when(refField(maxLog, StockDisclosurePullLog_.DATE).isNull())
                                                .then(refField(minDate, StockDisclosure_.ANNOUNCEMENT_DATE))

                                                .when(refField(deli, StockDelisted_.DELISTING_DATE).isNotNull()
                                                        .and(refField(maxLog, StockDisclosurePullLog_.DATE).greaterEqual(refField(deli, StockDelisted_.DELISTING_DATE)))
                                                )
                                                .then(SQLs.NULL)

                                                .when(refField(maxLog, StockDisclosurePullLog_.DATE).greaterEqual(endDateExp))
                                                .then(SQLs.NULL)

                                                .elseValue(refField(minDate, StockDisclosure_.ANNOUNCEMENT_DATE))

                                                .end()
                                                .as(StockDisclosure_.ANNOUNCEMENT_DATE)
                                        )
                                )
                                .from(minDate)
                                .leftJoin(maxLog).on(refField(maxLog, StockDisclosurePullLog_.STOCK_ID).equal(refField(minDate, StockDisclosure_.STOCK_ID)))
                                .leftJoin(deli).on(refField(deli, StockDisclosure_.STOCK_ID).equal(refField(minDate, StockDisclosure_.STOCK_ID)))
                                .asQuery()
                ).space()
                .select(s -> s.space(refField(rs, StockDisclosure_.ANNOUNCEMENT_DATE)))
                .from(rs)
                .where(refField(rs, StockDisclosure_.ANNOUNCEMENT_DATE).isNotNull())
                .limit(CONST_1)
                .asQuery();

        return session().queryOne(stmt, LocalDate.class);
    }

    @Override
    public boolean isCompleted(long stockId, String url, LocalDate announcementDate) {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockDisclosure_.id)
                .from(StockDisclosure_.T, AS, "t")
                .where(StockDisclosure_.stockId.equal(SQLs::literal, stockId))
                .and(StockDisclosure_.announcementDate.equal(SQLs::literal, announcementDate))
                .and(StockDisclosure_.url.equal(SQLs::literal, url))
                .and(StockDisclosure_.objectPath.isNotNull())
                .limit(CONST_1)
                .asQuery();
        return session().queryOne(stmt, Object.class) != null;
    }


}