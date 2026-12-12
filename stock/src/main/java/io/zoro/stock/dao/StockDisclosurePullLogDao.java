package io.zoro.stock.dao;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 公告拉取日志 DAO。
public interface StockDisclosurePullLogDao extends BaseDao {

    boolean existsPullLog(long stockId);

    /// 查询该股票在指定日期之前最近一次公告拉取日期。
    ///
    /// @return 没有日志时返回 `null`
    @Nullable
    LocalDate lastDateOfDate(long stockId, LocalDate date);

}
