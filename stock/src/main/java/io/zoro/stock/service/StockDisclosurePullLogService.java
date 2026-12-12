package io.zoro.stock.service;

import java.time.LocalDate;

/// 公告拉取日志服务。
public interface StockDisclosurePullLogService extends BaseService {

    boolean existsPullLog(long stockId);


    /// 判断该股票在指定日期是否还需要拉取公告。
    boolean notNeedPull(long stockId, LocalDate date);

    /// 在需要时记录该股票当天的拉取日志。
    void savePullLogIfNeed(long stockId, LocalDate date);

}
