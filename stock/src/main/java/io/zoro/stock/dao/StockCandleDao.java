package io.zoro.stock.dao;

import io.zoro.stock.domain.Stock;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/// Persistence and coverage queries on the `stock_candle` table.
public interface StockCandleDao extends BaseDao {

    @Nullable LocalDate maxCandleDate(long stockId);

    /// Close price of the latest stored candle, used as the base for derived fields.
    @Nullable BigDecimal lastCandleClose(long stockId);

    /// Stocks whose latest candle (with at least two rows) is missing a derived field.
    ///
    List<Stock> queryStocksWithCandleGap();

    /// Rescale historic candle turnover ratios from fraction to percent.
    ///
    /// Series already stored as percentages are left untouched, so this never double-scales.
    ///
    /// @return affected rows
    ///
    long rescaleCandleTurnoverRatio();

    @Nullable LocalDate minCandleDate();

    @Nullable LocalDate maxCandleDate();

    /// Stocks that have no candle row at all.
    ///
    List<Stock> queryStocksMissing();

    long countCoveredStocks();

    List<String> querySampleMissingStockCodes(int limit);

    /// Bulk delete all candles of the given stocks.
    ///
    void deleteByStocks(List<Long> stockIds);

}
