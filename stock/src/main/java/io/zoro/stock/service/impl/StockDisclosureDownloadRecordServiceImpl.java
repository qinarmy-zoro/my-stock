package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockDisclosureDownloadRecordDao;
import io.zoro.stock.domain.StockDisclosureDownloadRecord;
import io.zoro.stock.service.StockDisclosureDownloadRecordService;
import org.springframework.stereotype.Service;

import java.time.LocalDate;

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
    public long updateDownStatusIndependent(StockDisclosureDownloadRecord record) {
        return this.transactionTemplate.executeSingleWriteNonNullIndependent(_ -> {
            final long rowCount;
            rowCount = this.downloadRecordDao.updateDownStatus(record);
            if (rowCount < 1) {
                String m = String.format("updateDownStatus failed, rowCount = %s\n%s", rowCount, record);
                throw new IllegalArgumentException(m);
            }
            return rowCount;
        });

    }

    @Override
    public boolean isCompleted(long stockId, String url, LocalDate announcementDate) {
        return this.transactionTemplate.executeSingleNonNull(true,
                _ -> this.downloadRecordDao.isCompleted(stockId, url, announcementDate));
    }

    @Override
    public StockDisclosureDownloadRecordDao getDao() {
        return this.downloadRecordDao;
    }

}
