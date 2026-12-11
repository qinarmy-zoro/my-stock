package io.zoro.stock.service.impl;

import io.army.spring.sync.ArmySyncBaseService;
import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.BaseDao;
import io.zoro.stock.service.BaseService;

/// 暴露 Army `TransactionTemplate` 的 Service 基础实现。
public abstract class ArmyBaseService extends ArmySyncBaseService<BaseDao> implements BaseService {

    protected ArmyBaseService(TransactionTemplate transactionTemplate) {
        super(transactionTemplate);
    }

}
