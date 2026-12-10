package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockDao;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockStatus;
import io.zoro.stock.service.StockDelistedService;
import io.zoro.stock.service.StockSuspensionService;
import io.zoro.stock.service.StockSyncService;
import io.zoro.stock.support.AkStockInfo;
import io.zoro.stock.support.AkToolsClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/// Synchronizes the stock master data and the derived suspension/delisting states.
@Service("stockSyncService")
public class StockSyncServiceImpl extends ArmyBaseService implements StockSyncService {

    private final StockDao stockDao;

    private final StockSuspensionService suspensionService;

    private final StockDelistedService delistedService;

    private final AkToolsClient akToolsClient;

    public StockSyncServiceImpl(TransactionTemplate transactionTemplate, StockDao stockDao,
                                StockSuspensionService suspensionService,
                                StockDelistedService delistedService,
                                AkToolsClient akToolsClient) {
        super(transactionTemplate);

        this.stockDao = stockDao;
        this.suspensionService = suspensionService;
        this.delistedService = delistedService;
        this.akToolsClient = akToolsClient;
    }

    @Override
    public StockDao getDao() {
        return this.stockDao;
    }

    @Transactional(propagation = Propagation.NEVER)
    @Override
    public void syncAllStocks() {
        insertNewStocks();

        this.suspensionService.syncTodaySuspensions();
        this.delistedService.syncDelistedStocks();

        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
            this.stockDao.updateSuspensionStatus();
            this.stockDao.updateDelistedStatus();
        });
    }

    /// @see StockSyncServiceImpl#syncAllStocks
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

    /// @see StockSyncServiceImpl#insertNewStocks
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
