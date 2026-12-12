package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.BaseDao;
import io.zoro.stock.dao.DataPullLogDao;
import io.zoro.stock.domain.DataPullLog;
import io.zoro.stock.domain.PullType;
import io.zoro.stock.service.DataPullLogService;
import io.zoro.stock.support.DateUtils;
import io.zoro.stock.util.Constant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDate;
import java.util.List;

@Service("dataPullLogService")
public class DataPullLogServiceImpl extends ArmyBaseService implements DataPullLogService {

    private static final Logger LOG = LoggerFactory.getLogger(DataPullLogServiceImpl.class);


    private final DataPullLogDao dataPullLogDao;

    public DataPullLogServiceImpl(TransactionTemplate transactionTemplate, DataPullLogDao dataPullLogDao) {
        super(transactionTemplate);
        this.dataPullLogDao = dataPullLogDao;
    }

    @Override
    public boolean existsPullLog(PullType pullType) {
        return this.transactionTemplate.executeSingleNonNull(true, _
                -> this.dataPullLogDao.existsPullLog(pullType));
    }

    @Override
    public boolean notNeedPull(LocalDate date, PullType pullType) {
        final LocalDate lastPullDate;
        lastPullDate = this.transactionTemplate.executeSingle(true,
                _ -> this.dataPullLogDao.lastDateOfDate(date, pullType));


        final boolean notNeed = DateUtils.isNotNeedPullData(lastPullDate, date);

        if (notNeed) {
            LOG.info("{} 没有新的 {} 需要同步 ,已存在数据拉取日志,{}", date, pullType.display, Constant.AVOID_DUPLICATE_PULL_LOG);
        }
        return notNeed;
    }


    @Override
    public void savePullLogIfNeed(LocalDate date, PullType pullType) {
        if (existsPullLog(pullType) && DateUtils.isNotNeedSavePullLog(date)) {
            return;
        }
        final DataPullLog dataPullLog = new DataPullLog();
        dataPullLog.date = date;
        dataPullLog.pullType = pullType;

        final TransactionDefinition definition;
        definition = TransactionTemplate.of(Propagation.REQUIRES_NEW, Isolation.READ_COMMITTED, false);

        this.transactionTemplate.executeWithoutResult(definition,
                _ -> this.dataPullLogDao.batchSaveWithOnConflictDoNothing(List.of(dataPullLog)));

        LOG.info("{} {} 同步完成,已插入数据拉取日志,{}", pullType.display, date, Constant.AVOID_DUPLICATE_PULL_LOG);
    }


    @Override
    protected BaseDao getDao() {
        return this.dataPullLogDao;
    }
}
