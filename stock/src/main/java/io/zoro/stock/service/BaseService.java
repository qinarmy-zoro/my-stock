package io.zoro.stock.service;

import io.army.spring.sync.SyncBaseService;
import io.zoro.stock.domain.StockLog;

import java.util.List;


/// 由 Army DAO 支撑的 Service 标记接口。
public interface BaseService extends SyncBaseService {

    <T> void saveWithOnConflictDoNothing(T entity);

    /// 以独立事务保存一条日志。
    <T extends StockLog> void saveLog(T log);

    <T> void batchSaveWithOnConflictDoNothingIndependent(List<T> domainList);
}
