package io.zoro.stock.domain;

/// 停复牌记录的数据来源。
public enum SuspensionSource {

    /// 东方财富 `stock_tfp_em`。
    EASTMONEY,

    /// 百度股市通 `stock_calendar_suspend_baidu`。
    ///
    /// 历史数据来源；当前同步只写入东方财富，不再新增百度记录。
    BAIDU

}
