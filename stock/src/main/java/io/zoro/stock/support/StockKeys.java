package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;


/// DAO 层与同步流水线共用的唯一键构造方法。
///
public abstract class StockKeys {

    private StockKeys() {
        throw new UnsupportedOperationException();
    }

    /// 构造股票查询键：`exchange|code`。
    public static String stockKey(Exchange exchange, String code) {
        return exchange.name() + "|" + code;
    }
}
