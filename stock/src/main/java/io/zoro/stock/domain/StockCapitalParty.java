package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.Generator;
import io.army.annotation.Index;
import io.army.annotation.Param;
import io.army.annotation.Table;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.pojo.FieldAccessPojo;

/// Domain entity representing a **capital party** (资本方).
///
/// <p>Maps to `stock_db.stock_capital_party` with a unique index on `name`.
/// A capital party is a natural person, an institution or another listed company.
/// The holding facts (shares, ratio, report date) live in {@link StockCapitalHolding}.</p>
///
/// <p>When the party itself is a listed stock ({@link PartyType#LISTED_STOCK}), `stockId`
/// points to its row in {@link Stock}; otherwise `stockId` stays `null`.</p>
///
/// @see PartyType
/// @see StockCapitalHolding
@Table(name = "stock_capital_party", catalog = "postgres", schema = "stock_db",
        indexes = {
                @Index(name = "${DEFAULT}", unique = true, fieldList = "name"),
                @Index(name = "${DEFAULT}", fieldList = "stockId")
        },
        comment = "资本方")
public class StockCapitalParty extends BaseDomain<StockCapitalParty> implements FieldAccessPojo {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1767236600000"))
    @Column
    public long id;

    @Column(notNull = true, precision = 300, comment = "资本方名称")
    public String name;

    @Column(notNull = true, precision = 20, defaultValue = "'INSTITUTION'", comment = "资本方类型")
    public PartyType partyType;

    @Column(comment = "对应上市公司 id")
    public Long stockId;

    @Column(precision = 30, defaultValue = "'SINA'", comment = "数据来源")
    public String source;

}
