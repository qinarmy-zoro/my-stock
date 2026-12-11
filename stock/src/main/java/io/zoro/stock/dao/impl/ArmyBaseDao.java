package io.zoro.stock.dao.impl;

import io.army.criteria.Insert;
import io.army.criteria.LiteralMode;
import io.army.criteria.impl.Postgres;
import io.army.dao.ArmySyncBaseDao;
import io.army.meta.TableMeta;
import io.army.session.SyncSession;
import io.army.session.SyncSessionContext;
import io.zoro.stock.dao.BaseDao;

import java.util.List;

/// 注入 Army `SyncSessionContext` 的 DAO 基类实现。
///
/// 所有具体 DAO 都继承本类，从而获得 `save`、`batchSave`、`getByUnique`、
/// `rowCount` 等通用 CRUD 辅助方法。
public class ArmyBaseDao extends ArmySyncBaseDao implements BaseDao {

    protected ArmyBaseDao(SyncSessionContext sessionContext) {
        super(sessionContext);
    }


    @Override
    public <T> void batchSaveWithOnConflictDoNothing(List<T> domainList) {
        if (domainList.isEmpty()) {
            return;
        }

        final SyncSession session;
        session = session();

        final TableMeta<T> tableMeta;
        tableMeta = tableMetaOf(session, domainList.getFirst());

        final Insert stmt;
        stmt = Postgres.singleInsert()
                .literalMode(LiteralMode.LITERAL)
                .insertInto(tableMeta)
                .values(domainList)
                .onConflict()
                .doNothing()
                .asInsert();

        session.update(stmt);
    }

    /// @see io.army.dao.ArmySyncBaseDao#batchSaveLiteralMode
    @Override
    protected final LiteralMode batchSaveLiteralMode() {
        return LiteralMode.LITERAL;
    }

    @Override
    protected LiteralMode saveLiteralMode() {
        return LiteralMode.LITERAL;
    }
}
