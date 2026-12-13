package io.zoro.stock.dao.impl;

import io.army.criteria.Select;
import io.army.criteria.Update;
import io.army.criteria.impl.SQLs;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.StockDisclosureDownloadRecordDao;
import io.zoro.stock.domain.StockDisclosureDownloadRecord;
import io.zoro.stock.domain.StockDisclosureDownloadRecord_;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;

import static io.army.criteria.impl.SQLs.AS;
import static io.army.criteria.impl.SQLs.CONST_1;

/// {@link StockDisclosureDownloadRecordDao} 的 Army 实现。
@Repository("stockDisclosureDownloadRecordDao")
public class StockDisclosureDownloadRecordDaoImpl extends ArmyBaseDao implements StockDisclosureDownloadRecordDao {

    public StockDisclosureDownloadRecordDaoImpl(SyncSessionContext sessionContext) {
        super(sessionContext);
    }

    @Override
    public long updateDownStatus(StockDisclosureDownloadRecord record) {
        final Update stmt;
        stmt = SQLs.singleUpdate()
                .update(StockDisclosureDownloadRecord_.T, AS, "t")
                .set(StockDisclosureDownloadRecord_.fileHash, SQLs::literal, record.fileHash)
                .set(StockDisclosureDownloadRecord_.objectPath, SQLs::literal, record.objectPath)
                .where(StockDisclosureDownloadRecord_.stockId.equal(SQLs::literal, record.stockId))
                .and(StockDisclosureDownloadRecord_.url.equal(SQLs::literal, record.url))
                .and(StockDisclosureDownloadRecord_.announcementDate.equal(SQLs::literal, record.announcementDate))
                .asUpdate();

        return session().update(stmt);
    }

    @Override
    public boolean isCompleted(long stockId, String url, LocalDate announcementDate) {
        final Select stmt;
        stmt = SQLs.query()
                .select(StockDisclosureDownloadRecord_.id)
                .from(StockDisclosureDownloadRecord_.T, AS, "t")
                .where(StockDisclosureDownloadRecord_.stockId.equal(SQLs::literal, stockId))
                .and(StockDisclosureDownloadRecord_.url.equal(SQLs::literal, url))
                .and(StockDisclosureDownloadRecord_.announcementDate.equal(SQLs::literal, announcementDate))
                .and(StockDisclosureDownloadRecord_.fileHash.isNotNull())
                .and(StockDisclosureDownloadRecord_.objectPath.isNotNull())
                .limit(CONST_1)
                .asQuery();
        return session().queryOne(stmt, Object.class) != null;
    }
}
