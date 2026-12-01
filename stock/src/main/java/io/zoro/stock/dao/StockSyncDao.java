package io.zoro.stock.dao;

import io.zoro.stock.domain.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/// Persistence operations required by the **stock synchronizer**.
///
/// <p>All mutating methods run inside the caller's Army transaction. Idempotency is achieved at
/// service level by loading existing unique keys first, therefore this DAO only offers plain
/// `save` / `batchSave` / `updateField` operations.</p>
public interface StockSyncDao extends BaseDao {

    /*################################## stock ##################################*/

    List<Stock> queryAllStocks();

    Stock findStock(String exchange, String code);

    void saveStock(Stock stock);

    void updateStockField(long id, String fieldName, Object fieldValue);

    /*################################## board / industry ##################################*/

    List<StockBoard> queryAllBoards();

    void saveBoard(StockBoard board);

    List<StockIndustry> queryAllIndustries();

    void saveIndustry(StockIndustry industry);

    /*################################## candle ##################################*/

    LocalDate maxCandleDate(long stockId);

    /// Close price of the latest stored candle, used as the base for derived fields.
    BigDecimal lastCandleClose(long stockId);

    void saveCandles(List<StockCandle> candles);

    /*################################## company / business ##################################*/

    StockCompany findCompany(long stockId);

    void saveCompany(StockCompany company);

    StockBusiness findBusiness(long stockId);

    void saveBusiness(StockBusiness business);

    /*################################## business segment ##################################*/

    Set<String> querySegmentKeys(long stockId);

    void saveSegments(List<StockBusinessSegment> segments);

    /*################################## capital ##################################*/

    StockCapitalParty findCapitalParty(String name);

    List<StockCapitalParty> queryAllCapitalParties();

    void saveCapitalParty(StockCapitalParty party);

    Set<String> queryHoldingKeys(long stockId);

    void saveHoldings(List<StockCapitalHolding> holdings);

    /*################################## announcement ##################################*/

    Set<String> queryAnnouncementKeys(long stockId);

    /// Latest stored announcement publish time, used as the incremental lower bound.
    LocalDateTime maxAnnouncementTime(long stockId);

    void saveAnnouncement(StockAnnouncement announcement);

    List<StockAnnouncement> queryAnnouncementsByStatus(AnnouncementStatus status, int limit);

    void updateAnnouncementField(long id, String fieldName, Object fieldValue);

    /*################################## repair (step 3) ##################################*/

    /// Bulk delete all candles of the given stocks. Candle columns are `updatable = false`, so
    /// repairing mis-mapped / missing candle fields requires a delete followed by a re-pull.
    void deleteCandlesByStocks(List<Long> stockIds);

    /// Bulk delete company profiles of the given stocks so the company phase re-fetches them.
    void deleteCompaniesByStocks(List<Long> stockIds);

    /// Bulk delete business intro and segment rows of the given stocks so the business phase
    /// re-fetches them with the provider-correct field mapping.
    void deleteBusinessByStocks(List<Long> stockIds);

    /*################################## checkpoint ##################################*/

    StockSyncCheckpoint findCheckpoint(SyncTaskType taskType, String targetKey);

    List<StockSyncCheckpoint> queryCheckpoints();

    void saveCheckpoint(StockSyncCheckpoint checkpoint);

    void updateCheckpointField(long id, String fieldName, Object fieldValue);

}
