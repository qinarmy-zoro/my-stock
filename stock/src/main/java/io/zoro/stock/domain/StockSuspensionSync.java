package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.Table;

import java.time.LocalDate;

/// 停复牌数据已同步日期的不可变日志。
///
/// 主键就是同步日期本身。存在一行表示该日期已同步；
/// 缺少一行表示尚未同步。失败的尝试不会留下任何行。
@Table(name = "stock_suspension_sync", immutable = true, comment = "停复牌同步日期")
public class StockSuspensionSync extends MinBaseDomain<StockSuspensionSync> {

    @Column(notNull = true, updatable = false, comment = "同步日期")
    public LocalDate id;

}
