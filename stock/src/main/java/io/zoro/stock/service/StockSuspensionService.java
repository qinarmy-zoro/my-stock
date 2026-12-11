package io.zoro.stock.service;

/// 拉取并持久化停牌/复牌记录的 Service。
public interface StockSuspensionService extends BaseService {

    /// 从最近一次记录的日期起同步停牌/复牌数据，直至最近一个已结束的交易日。
    ///
    /// 仅在 20:00（收盘后五小时）之后才包含今天。当尚无同步日期时，从 2010-01-01 开始回补历史。
    /// 交易所不在 `stock` 表中的行会被跳过。每个尝试过的日期仅在成功后写入不可变的
    /// `stock_suspension_sync` 日志。
    void syncTodaySuspensions();

}
