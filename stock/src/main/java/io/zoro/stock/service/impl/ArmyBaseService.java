package io.zoro.stock.service.impl;

import io.army.spring.sync.ArmySyncBaseService;
import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.BaseDao;
import io.zoro.stock.domain.StockLog;
import io.zoro.stock.service.BaseService;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;
import java.util.function.Consumer;

/// 暴露 Army `TransactionTemplate` 的 Service 基础实现。
public abstract class ArmyBaseService extends ArmySyncBaseService<BaseDao> implements BaseService {

    protected ArmyBaseService(TransactionTemplate transactionTemplate) {
        super(transactionTemplate);
    }


    @Override
    public <T> void saveWithOnConflictDoNothing(T entity) {
        this.transactionTemplate.executeSingleWithoutResult(_ -> {
            getDao().batchSaveWithOnConflictDoNothing(List.of(entity));
        });

    }

    @Override
    public <T> void safeBatchSaveWithOnConflictDoNothing(List<T> domainList) {
        final Consumer<TransactionStatus> action;
        action = _ -> getDao().batchSaveWithOnConflictDoNothing(domainList);

        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            final TransactionDefinition definition;
            definition = TransactionTemplate.of(Propagation.REQUIRES_NEW, Isolation.READ_COMMITTED, false);

            this.transactionTemplate.executeWithoutResult(definition, action);
        } else {
            this.transactionTemplate.executeSingleWithoutResult(action);
        }

    }

    @Override
    public <T extends StockLog> void saveLog(T log) {
        final Consumer<TransactionStatus> action;
        action = _ -> getDao().batchSaveWithOnConflictDoNothing(List.of(log));

        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            final TransactionDefinition definition;
            definition = TransactionTemplate.of(Propagation.REQUIRES_NEW, Isolation.READ_COMMITTED, false);

            this.transactionTemplate.executeWithoutResult(definition, action);
        } else {
            this.transactionTemplate.executeSingleWithoutResult(action);
        }
    }


}
