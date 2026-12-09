package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.HoldingType;
import io.zoro.stock.domain.SegmentType;

import java.time.LocalDate;

/// Unique-key builders shared by the DAO layer and the sync pipeline.
///
/// These keys must stay aligned with the database unique constraints
/// `uk_stock_business_segment` and `uk_stock_capital_holding`.
public abstract class StockKeys {

    private StockKeys() {
        throw new UnsupportedOperationException();
    }

    /// Build the stock lookup key: `exchange|code`.
    public static String stockKey(Exchange exchange, String code) {
        return exchange.name() + "|" + code;
    }

    /// Build the unique key aligned with `uk_stock_business_segment`.
    public static String segmentKey(LocalDate reportDate, SegmentType segmentType, String segmentName) {
        return reportDate + "|" + segmentType + "|" + segmentName;
    }

    /// Build the unique key aligned with `uk_stock_capital_holding`.
    public static String holdingKey(long capitalPartyId, HoldingType holdingType, LocalDate reportDate) {
        return capitalPartyId + "|" + holdingType + "|" + reportDate;
    }
}
