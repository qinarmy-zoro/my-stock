package io.zoro.stock.service.impl;

import io.army.spring.sync.ArmySyncBaseService;
import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.BaseDao;
import io.zoro.stock.service.BaseService;

/// Base service implementation exposing the Army `TransactionTemplate`.
public abstract class ArmyBaseService extends ArmySyncBaseService<BaseDao> implements BaseService {

    protected ArmyBaseService(TransactionTemplate transactionTemplate) {
        super(transactionTemplate);
    }

}
