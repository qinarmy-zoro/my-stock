package io.zoro.stock.dao;

import io.army.dao.SyncBaseDao;

import java.util.List;

/// 所有基于 Army 同步会话的股票 DAO 标记接口。
///
/// 在 Army `SyncBaseDao` 的 CRUD 契约之上，补充 PostgreSQL `ON CONFLICT DO NOTHING`
/// 的插入辅助方法。
public interface BaseDao extends SyncBaseDao {


    /// 以 `ON CONFLICT DO NOTHING` 批量插入。
    ///
    /// 冲突行逐条跳过，不冲突的行正常插入。
    /// 空列表为空操作。
    ///
    /// @param domainList 待插入的实体；所有元素必须是同一实体类型
    /// @param <T>        实体类型
    <T> void batchSaveWithOnConflictDoNothing(List<T> domainList);

}
