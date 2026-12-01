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

    /*################################## checkpoint ##################################*/

    StockSyncCheckpoint findCheckpoint(SyncTaskType taskType, String targetKey);

    List<StockSyncCheckpoint> queryCheckpoints();

    void saveCheckpoint(StockSyncCheckpoint checkpoint);

    void updateCheckpointField(long id, String fieldName, Object fieldValue);

}
