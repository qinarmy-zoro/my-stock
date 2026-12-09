package io.zoro.stock.dao;

import io.zoro.stock.domain.AnnouncementStatus;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockAnnouncement;
import org.jspecify.annotations.Nullable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/// Persistence and coverage queries on the `stock_announcement` table.
public interface StockAnnouncementDao extends BaseDao {

    Set<String> queryAnnouncementKeys(long stockId);

    /// Latest stored announcement publish time, used as the incremental lower bound.
    @Nullable LocalDateTime maxAnnouncementTime(long stockId);

    List<StockAnnouncement> queryAnnouncementsByStatus(AnnouncementStatus status, int limit);

    /// Rows whose PDF still needs transfer: `PENDING` rows plus `FAILED` rows below the retry cap.
    ///
    List<StockAnnouncement> queryDownloadable(int maxRetryCount, int limit);

    void updateAnnouncementField(long id, String fieldName, Object fieldValue);

    long countAnnouncements(AnnouncementStatus status);

    /// Stocks that have no announcement row.
    ///
    List<Stock> queryStocksMissing();

    long countCoveredStocks();

    List<String> querySampleMissingStockCodes(int limit);

}
