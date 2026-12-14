package io.zoro.stock.service;

import io.zoro.stock.domain.StockDisclosure;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 股票信息披露公告同步服务。
public interface StockDisclosureService extends BaseService {

    /// 同步未退市股票在指定回溯窗口内的公告。
    void syncDisclosures();

    void saveDisclosureIndependent(StockDisclosure disclosure);

    /// 查询该股票最新一条公告日期。
    ///
    /// @return 没有公告时返回 `null`
    @Nullable
    LocalDate queryLatestAnnouncementDate(long stockId);

    @Nullable
    LocalDate queryStartDateForSync(long stockId, LocalDate endDate);

    boolean isCompleted(long stockId, String url, LocalDate announcementDate);

}
