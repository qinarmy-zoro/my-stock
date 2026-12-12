package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockDisclosurePullLogDao;
import io.zoro.stock.domain.StockDisclosurePullLog;
import io.zoro.stock.service.StockDisclosurePullLogService;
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

/// 公告拉取日志服务实现。
@Service("stockDisclosurePullLogService")
public class StockDisclosurePullLogServiceImpl extends ArmyBaseService implements StockDisclosurePullLogService {

    private static final Logger LOG = LoggerFactory.getLogger(StockDisclosurePullLogServiceImpl.class);


    private final StockDisclosurePullLogDao disclosurePullLogDao;

    public StockDisclosurePullLogServiceImpl(TransactionTemplate transactionTemplate,
                                             StockDisclosurePullLogDao disclosurePullLogDao) {
        super(transactionTemplate);
        this.disclosurePullLogDao = disclosurePullLogDao;
    }

    @Override
    public boolean existsPullLog(long stockId) {
        return this.transactionTemplate.executeSingleNonNull(true,
                _ -> this.disclosurePullLogDao.existsPullLog(stockId));
    }

    @Override
    public boolean notNeedPull(long stockId, LocalDate date) {
        final LocalDate lastPullDate;
        lastPullDate = this.transactionTemplate.executeSingle(true,
                _ -> this.disclosurePullLogDao.lastDateOfDate(stockId, date));

        final boolean notNeed = DateUtils.isNotNeedPullData(lastPullDate, date);

        if (notNeed) {
            LOG.info("stock {} 没有新的公告需要同步, 已存在拉取日志, {}", stockId,
                    Constant.AVOID_DUPLICATE_PULL_LOG);
        }

        return notNeed;
    }

    @Override
    public void savePullLogIfNeed(long stockId, LocalDate date) {

        if (existsPullLog(stockId) && DateUtils.isNotNeedSavePullLog(date)) {
            return;
        }

        final StockDisclosurePullLog pullLog;
        pullLog = new StockDisclosurePullLog();
        pullLog.stockId = stockId;
        pullLog.date = date;

        final TransactionDefinition definition;
        definition = TransactionTemplate.of(Propagation.REQUIRES_NEW, Isolation.READ_COMMITTED, false);

        this.transactionTemplate.executeWithoutResult(definition,
                _ -> this.disclosurePullLogDao.batchSaveWithOnConflictDoNothing(List.of(pullLog)));

        LOG.info("stock {} {} 公告拉取完成, 已插入拉取日志, {}", stockId, date,
                Constant.AVOID_DUPLICATE_PULL_LOG);
    }

    @Override
    public StockDisclosurePullLogDao getDao() {
        return this.disclosurePullLogDao;
    }

}
