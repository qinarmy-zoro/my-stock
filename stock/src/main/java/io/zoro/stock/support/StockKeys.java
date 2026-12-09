package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;


/// Unique-key builders shared by the DAO layer and the sync pipeline.
///
public abstract class StockKeys {

    private StockKeys() {
        throw new UnsupportedOperationException();
    }

    /// Build the stock lookup key: `exchange|code`.
    public static String stockKey(Exchange exchange, String code) {
        return exchange.name() + "|" + code;
    }
}
