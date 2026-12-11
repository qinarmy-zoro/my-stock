package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.BaseDao;
import io.zoro.stock.dao.DataPullLogDao;
import io.zoro.stock.domain.DataPullLog;
import io.zoro.stock.domain.PullType;
import io.zoro.stock.service.DataPullLogService;
import io.zoro.stock.support.DateUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service("dataPullLogService")
public class DataPullLogServiceImpl extends ArmyBaseService implements DataPullLogService {

    private final DataPullLogDao dataPullLogDao;

    public DataPullLogServiceImpl(TransactionTemplate transactionTemplate, DataPullLogDao dataPullLogDao) {
        super(transactionTemplate);
        this.dataPullLogDao = dataPullLogDao;
    }


    @Override
    public boolean existsPullLog(LocalDate date, PullType pullType) {
        return this.transactionTemplate.executeSingleNonNull(true,
                _ -> this.dataPullLogDao.existsPullLog(date, pullType));
    }

    @Override
    public boolean notNeedPull(LocalDate date, PullType pullType) {
        return this.transactionTemplate.executeSingleNonNull(true,
                _ -> this.dataPullLogDao.notNeedPull(date, pullType));
    }

    @Override
    public void savePullLogIfNeed(LocalDate date, PullType pullType) {
        final LocalDateTime now = LocalDateTime.now();

        if (now.toLocalDate().equals(date) && !DateUtils.isNeedSavePullLog(now)) {
            return;
        }

        final DataPullLog dataPullLog = new DataPullLog();
        dataPullLog.date = date;
        dataPullLog.pullType = pullType;

        final TransactionDefinition definition;
        definition = TransactionTemplate.of(Propagation.REQUIRES_NEW, Isolation.READ_COMMITTED, false);

        this.transactionTemplate.executeWithoutResult(definition,
                _ -> this.dataPullLogDao.batchSaveWithOnConflictDoNothing(List.of(dataPullLog)));
    }


    @Override
    protected BaseDao getDao() {
        return this.dataPullLogDao;
    }
}
