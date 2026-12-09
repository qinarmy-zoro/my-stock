package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.Table;

import java.time.LocalDate;

/// Immutable log of dates that have been synchronized for suspension/resumption data.
///
/// The primary key is the sync date itself. A row means the date was synchronized;
/// a missing row means it was not. Failed attempts leave no row.
@Table(name = "stock_suspension_sync", immutable = true, comment = "停复牌同步日期")
public class StockSuspensionSync extends MinBaseDomain<StockSuspensionSync> {

    @Column(notNull = true, updatable = false, comment = "同步日期")
    public LocalDate id;

}
