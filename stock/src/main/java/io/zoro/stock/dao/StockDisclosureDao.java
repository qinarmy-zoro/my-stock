package io.zoro.stock.dao;

import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 股票信息披露公告 DAO。
public interface StockDisclosureDao extends BaseDao {

    /// 查询该股票最新一条公告日期。
    ///
    /// @return 没有公告时返回 `null`
    @Nullable
    LocalDate queryLatestAnnouncementDate(long stockId);

    @Nullable
    LocalDate queryStartDateForSync(long stockId, LocalDate endDate);

    boolean isCompleted(long stockId, String url, LocalDate announcementDate);



}
