package io.zoro.stock.dao;

import io.zoro.stock.support.CandleDateRange;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 不复权日线 DAO。
public interface StockCandleDao extends BaseDao {

    /// 查询单只股票的同步区间：已有 K 线时从最新日期的下一天开始，
    /// 否则从上市日期开始，截止到 `endDate`。
    ///
    /// @return 既无 K 线也无上市日期时返回 `null`
    @Nullable CandleDateRange querySyncRange(long stockId, LocalDate endDate);

    @Nullable
    LocalDate lastTradeDate();


}
