package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockSuspensionDao;
import io.zoro.stock.domain.StockSuspension;
import io.zoro.stock.service.StockSuspensionService;
import io.zoro.stock.support.AkSuspensionInfo;
import io.zoro.stock.support.AkToolsClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;

import java.time.LocalDate;
import java.util.List;

/// Pulls suspension/resumption records and stores them in `stock_suspension`.
@Service("stockSuspensionService")
public class StockSuspensionServiceImpl extends ArmyBaseService implements StockSuspensionService {

    private final AkToolsClient akToolsClient;

    private final StockSuspensionDao suspensionDao;

    public StockSuspensionServiceImpl(TransactionTemplate transactionTemplate, AkToolsClient akToolsClient,
                                      StockSuspensionDao suspensionDao) {
        super(transactionTemplate);

        this.akToolsClient = akToolsClient;
        this.suspensionDao = suspensionDao;
    }

    @Override
    public StockSuspensionDao getDao() {
        return this.suspensionDao;
    }

    @Override
    public void sync() {
        final LocalDate date;
        date = LocalDate.now();
        final List<AkSuspensionInfo> rows;
        rows = this.akToolsClient.suspendedStocks(date);

        final List<StockSuspension> suspensions;
        suspensions = rows.stream()
                .filter(row -> row.source != null && row.code != null && row.name != null
                        && row.suspendStartDate != null)
                .map(StockSuspensionServiceImpl::toDomain)
                .toList();

        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                _ -> this.suspensionDao.batchSaveWithOnConflictIgnore(suspensions));
    }

    /// @see StockSuspensionServiceImpl#sync
    private static StockSuspension toDomain(AkSuspensionInfo info) {
        final StockSuspension suspension;
        suspension = new StockSuspension();

        suspension.source = info.source;
        suspension.code = info.code;
        suspension.name = info.name;
        suspension.exchangeCode = info.exchangeCode;

        suspension.suspendStartDate = info.suspendStartDate;
        suspension.suspendEndDate = info.suspendEndDate;
        suspension.resumeDate = info.resumeDate;
        suspension.expectedResumeDate = info.expectedResumeDate;

        suspension.sourceSequence = info.sequence;
        suspension.suspendPeriod = info.suspendPeriod;
        suspension.suspendReason = info.suspendReason;
        suspension.suspendDescription = info.suspendDescription;

        suspension.market = info.market;
        suspension.marketType = info.marketType;
        suspension.marketValue = info.marketValue;
        suspension.announcementDate = info.announcementDate;
        suspension.announcementTime = info.announcementTime;

        suspension.securityType = info.securityType;
        suspension.skipFlag = info.skip;

        return suspension;
    }

}
