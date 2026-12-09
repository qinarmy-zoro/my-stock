package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockDelistedDao;
import io.zoro.stock.domain.StockDelisted;
import io.zoro.stock.service.StockDelistedService;
import io.zoro.stock.support.AkDelistedStockInfo;
import io.zoro.stock.support.AkToolsClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/// Pulls the delisted-stock lists and stores every new `(exchange, code)` row.
@Service("stockDelistedService")
public class StockDelistedServiceImpl extends ArmyBaseService implements StockDelistedService {

    private final AkToolsClient akToolsClient;

    private final StockDelistedDao delistedDao;

    public StockDelistedServiceImpl(TransactionTemplate transactionTemplate, AkToolsClient akToolsClient,
                                    StockDelistedDao delistedDao) {
        super(transactionTemplate);

        this.akToolsClient = akToolsClient;
        this.delistedDao = delistedDao;
    }

    @Override
    public StockDelistedDao getDao() {
        return this.delistedDao;
    }

    @Transactional(propagation = Propagation.NEVER)
    @Override
    public List<StockDelisted> syncDelistedStocks() {
        final List<AkDelistedStockInfo> rows;
        rows = this.akToolsClient.delistedStocks();

        final List<StockDelisted> delisted;
        delisted = rows.stream()
                .filter(row -> row.code != null)
                .map(StockDelistedServiceImpl::toDomain)
                .toList();

        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                _ -> this.delistedDao.batchSaveWithOnConflictDoNothing(delisted));

        return delisted;
    }

    /// @see StockDelistedServiceImpl#syncDelistedStocks
    private static StockDelisted toDomain(AkDelistedStockInfo info) {
        final StockDelisted delisted;
        delisted = new StockDelisted();

        delisted.exchange = info.exchange;
        delisted.code = info.code;
        delisted.name = info.name;
        delisted.listingDate = info.listingDate;
        delisted.delistingDate = info.delistingDate;

        return delisted;
    }

}
