package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.BaseDao;
import io.zoro.stock.dao.DataPullLogDao;
import io.zoro.stock.domain.DataPullLog;
import io.zoro.stock.domain.PullType;
import io.zoro.stock.service.DataPullLogService;
import io.zoro.stock.support.DateUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;

import java.time.LocalDate;
import java.time.LocalDateTime;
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
    public boolean existsPullLog(LocalDate date, PullType pullType) {
        return this.transactionTemplate.executeSingleNonNull(true,
                _ -> this.dataPullLogDao.existsPullLog(date, pullType));
    }

    @Override
    public boolean notNeedPull(LocalDate date, PullType pullType) {
        final boolean notNeed;
        notNeed = this.transactionTemplate.executeSingleNonNull(true,
                _ -> this.dataPullLogDao.notNeedPull(date, pullType));
        if (notNeed) {
            LOG.info("{} 没有新的 {} 需要同步 ,已存在数据拉取日志,应该避免重复同步造成上游API调用频率限制.", date, pullType.display);
        }
        return notNeed;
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

        LOG.info("{} {} 同步完成,已插入数据拉取日志,应该避免重复同步造成上游API调用频率限制.", pullType.display, date);
    }


    @Override
    protected BaseDao getDao() {
        return this.dataPullLogDao;
    }
}
