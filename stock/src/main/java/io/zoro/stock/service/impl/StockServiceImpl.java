package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockDao;
import io.zoro.stock.domain.PullType;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockStatus;
import io.zoro.stock.service.DataPullLogService;
import io.zoro.stock.service.StockDelistedService;
import io.zoro.stock.service.StockService;
import io.zoro.stock.service.StockSuspensionService;
import io.zoro.stock.support.AkStockInfo;
import io.zoro.stock.support.AkToolsClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/// 同步股票主数据以及由之派生的停牌/退市状态。
@Service("stockSyncService")
public class StockServiceImpl extends ArmyBaseService implements StockService {

    private static final Logger LOG = LoggerFactory.getLogger(StockServiceImpl.class);

    private final StockDao stockDao;

    private final StockSuspensionService suspensionService;

    private final StockDelistedService delistedService;

    private final DataPullLogService dataPullLogService;

    private final AkToolsClient akToolsClient;

    public StockServiceImpl(TransactionTemplate transactionTemplate, StockDao stockDao,
                            StockSuspensionService suspensionService,
                            StockDelistedService delistedService,
                            DataPullLogService dataPullLogService,
                            AkToolsClient akToolsClient) {
        super(transactionTemplate);

        this.stockDao = stockDao;
        this.suspensionService = suspensionService;
        this.delistedService = delistedService;
        this.dataPullLogService = dataPullLogService;
        this.akToolsClient = akToolsClient;
    }

    @Override
    public StockDao getDao() {
        return this.stockDao;
    }

    @Transactional(propagation = Propagation.NEVER)
    @Override
    public void syncAllStocks() {
        final LocalDateTime now = LocalDateTime.now();
        final LocalDate today = now.toLocalDate();

        if (this.dataPullLogService.notNeedPull(today, PullType.STOCK)) {
            return;
        }

        insertNewStocks();

        this.suspensionService.syncTodaySuspensions();
        this.delistedService.syncDelistedStocks();

        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
            this.stockDao.updateNormalStatus();
            this.stockDao.updateSuspensionStatus();
            this.stockDao.updateDelistedStatus();
        });

        this.dataPullLogService.savePullLogIfNeed(today, PullType.STOCK);

    }

    @Override
    public List<Stock> queryStockForSyncData() {
        return this.transactionTemplate.executeSingleNonNull(true,
                _ -> this.stockDao.queryStockForSyncData());
    }

    @Override
    public Map<String, Stock> queryStockMap() {
        return this.transactionTemplate.executeSingleNonNull(true,
                _ -> this.stockDao.queryStockMap());
    }

    /// @see StockServiceImpl#syncAllStocks
    private void insertNewStocks() {
        final List<AkStockInfo> rows;
        rows = this.akToolsClient.stockList();

        final List<Stock> toInsert;
        toInsert = new ArrayList<>(rows.size());
        for (AkStockInfo row : rows) {
            if (row.code == null || row.name == null) {
                continue;
            }

            toInsert.add(buildStock(row));
        } // loop

        if (!toInsert.isEmpty()) {
            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                    _ -> this.stockDao.batchSaveWithOnConflictDoNothing(toInsert));
        }
    }

    /// @see StockServiceImpl#insertNewStocks
    private static Stock buildStock(AkStockInfo info) {
        final Stock stock;
        stock = new Stock();

        stock.exchange = info.exchange;
        stock.code = info.code;
        stock.name = info.name;
        stock.fullName = info.companyFullName != null ? info.companyFullName : info.securityFullName;

        stock.listingDate = info.listingDate;
        stock.status = StockStatus.UNKNOWN;

        return stock;
    }

}
