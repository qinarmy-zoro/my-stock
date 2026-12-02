package io.zoro.stock.dao;

import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockCandle;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/// Persistence and coverage queries on the `stock_candle` table.
public interface StockCandleDao extends BaseDao {

    LocalDate maxCandleDate(long stockId);

    /// Close price of the latest stored candle, used as the base for derived fields.
    BigDecimal lastCandleClose(long stockId);

    void saveCandles(List<StockCandle> candles);

    /// Stocks whose latest candle (with at least two rows) is missing a derived field.
    List<Stock> queryStocksWithCandleGap();

    /// Rescale historic candle turnover ratios from fraction to percent.
    ///
    /// <p>Series already stored as percentages are left untouched, so this never double-scales.</p>
    ///
    /// @return affected rows
    long rescaleCandleTurnoverRatio();

    LocalDate minCandleDate();

    LocalDate maxCandleDate();

    /// Stocks that have no candle row at all.
    List<Stock> queryStocksMissing();

    long countCoveredStocks();

    List<String> querySampleMissingStockCodes(int limit);

    /// Bulk delete all candles of the given stocks.
    void deleteByStocks(List<Long> stockIds);

}
