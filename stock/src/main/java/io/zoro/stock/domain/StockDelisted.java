package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 从上海和深圳证券交易所拉取的退市股票列表。
///
/// 该表以 `(exchange, code)` 而不是 `stock.id` 作为键，因为退市公司
/// 可能并不存在于在市 `stock` 表中。
@Table(name = "stock_delisted",
        indexes = {
                @Index(name = "${DEFAULT_VALUE}", unique = true, fieldList = {"exchange", "code"})
        },
        comment = "退市股票")
public class StockDelisted extends BaseDomain<StockDelisted> {

    @Generator(value = SNOWFLAKE8,
            params = @Param(name = Snowflake8Generator.START_TIME, value = "1796838388825"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, precision = 10, comment = "交易所代码")
    public Exchange exchange;

    @Column(notNull = true, updatable = false, precision = 15, comment = "股票代码")
    public String code;

    @Column(notNull = true, precision = 130, comment = "股票简称")
    public String name;

    @Column(comment = "上市日期")
    public @Nullable LocalDate listingDate;

    @Column(comment = "退市日期")
    public @Nullable LocalDate delistingDate;

}
