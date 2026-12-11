package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.Objects;

/// 沪深交易所终止上市公司列表中的一行。
///
/// 数据来源：
///
/// - 上交所 `stock_info_sh_delist`（`symbol=全部`）
/// - 深交所 `stock_info_sz_delist`（`symbol=终止上市公司`）
///
/// 官方页面：
/// [上交所终止上市公司](https://www.sse.com.cn/assortment/stock/list/delisting/)、
/// [深交所暂停/终止上市公司](https://www.szse.cn/market/stock/suspend/index.html)。
public class AkDelistedStockInfo {

    /// 股票代码。
    ///
    /// 官方列名：`公司代码`（上交所）、`证券代码`（深交所）；官方类型：`str`。
    /// 可选性：否，两个接口都返回代码列。
    public String code;

    /// 公司简称或证券简称。
    ///
    /// 官方列名：`公司简称`（上交所）、`证券简称`（深交所）；官方类型：`str`。
    /// 可选性：否，两个接口都返回简称列。
    public String name;

    /// 交易所；由数据来源接口决定，不是 AKShare 输出列。
    ///
    /// 上交所固定为 `SH`，深交所固定为 `SZ`。
    /// 可选性：否，两个接口各对应一个交易所，映射时必定赋值。
    public Exchange exchange;

    /// 上市日期。
    ///
    /// 官方列名：`上市日期`；官方类型：`object`（日期）。
    /// 可选性：否，两个接口都返回该列；个别公司的值可能为空。
    public @Nullable LocalDate listingDate;

    /// 退市日期。
    ///
    /// 上交所官方列名为 `暂停上市日期`，深交所为 `终止上市日期`；两者统一映射到这里。
    /// 官方类型：`object`（日期）。可选性：否，两个接口都返回对应日期列；个别值可能为空。
    public @Nullable LocalDate delistingDate;

    /// 同一交易所和代码视为同一条记录。
    @Override
    public boolean equals(Object obj) {
        final boolean match;
        if (obj == this) {
            match = true;
        } else if (obj instanceof AkDelistedStockInfo other) {
            match = this.exchange == other.exchange
                    && Objects.equals(this.code, other.code);
        } else {
            match = false;
        }

        return match;
    }

    /// @see AkDelistedStockInfo#equals
    @Override
    public int hashCode() {
        return Objects.hash(this.exchange, this.code);
    }

}
