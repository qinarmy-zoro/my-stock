package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockDisclosureDownloadRecordDao;
import io.zoro.stock.domain.StockDisclosureDownloadRecord;
import io.zoro.stock.service.StockDisclosureDownloadRecordService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/// 公告下载记录服务实现。
@Service("stockDisclosureDownloadRecordService")
public class StockDisclosureDownloadRecordServiceImpl extends ArmyBaseService
        implements StockDisclosureDownloadRecordService {

    private final StockDisclosureDownloadRecordDao downloadRecordDao;

    public StockDisclosureDownloadRecordServiceImpl(TransactionTemplate transactionTemplate,
                                                    StockDisclosureDownloadRecordDao downloadRecordDao) {
        super(transactionTemplate);
        this.downloadRecordDao = downloadRecordDao;
    }

    @Override
    public long safeUpdateDownStatus(StockDisclosureDownloadRecord record) {
        final TransactionCallback<Long> action;
        action = _ -> {
            final long rowCount;
            rowCount = this.downloadRecordDao.updateDownStatus(record);
            if (rowCount < 1) {
                String m = String.format("updateDownStatus failed, rowCount = %s\n%s", rowCount, record);
                throw new IllegalArgumentException(m);
            }
            return rowCount;
        };

        final long rowCount;
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            final TransactionDefinition definition;
            definition = TransactionTemplate.of(Propagation.REQUIRES_NEW, Isolation.READ_COMMITTED, false);

            rowCount = this.transactionTemplate.executeNonNull(definition, action);
        } else {
            rowCount = this.transactionTemplate.executeSingleNonNull(false, action);
        }


        return rowCount;

    }

    @Override
    public StockDisclosureDownloadRecordDao getDao() {
        return this.downloadRecordDao;
    }

}
