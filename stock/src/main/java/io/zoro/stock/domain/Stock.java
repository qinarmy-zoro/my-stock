package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.Generator;
import io.army.annotation.Index;
import io.army.annotation.Param;
import io.army.annotation.Table;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.pojo.FieldAccessPojo;

import java.time.LocalDate;

/// Domain entity representing a **listed A-share stock**.
///
/// <p>Maps to `stock_db.stock` with a unique composite index on `(exchange, code)`.
/// One row per stock, holding the identity and listing status only; business details live in
/// {@link StockCompany} / {@link StockBusiness}.</p>
///
/// ### Table Schema Overview
/// | Column           | Type           | Description                          |
/// |------------------|----------------|--------------------------------------|
/// | `id`             | `BIGINT`       | Snowflake-8 primary key              |
/// | `exchange`       | `VARCHAR(10)`  | SHSE / SZSE / BJSE                   |
/// | `code`           | `VARCHAR(15)`  | stock ticker                         |
/// | `name`           | `VARCHAR(130)` | short name                           |
/// | `status`         | `VARCHAR(20)`  | {@link StockStatus}                  |
/// | `board_id`       | `BIGINT`       | {@link StockBoard} reference         |
/// | `industry_id`    | `BIGINT`       | {@link StockIndustry} reference      |
/// | `listing_date`   | `DATE`         | listing date                         |
///
/// @see StockStatus
/// @see BaseDomain
@Table(name = "stock", catalog = "postgres", schema = "stock_db",
        indexes = {
                @Index(name = "${DEFAULT}", unique = true, fieldList = {"exchange", "code"}),
                @Index(name = "${DEFAULT}", fieldList = "code"),
                @Index(name = "${DEFAULT}", fieldList = "name"),
                @Index(name = "${DEFAULT}", fieldList = "boardId"),
                @Index(name = "${DEFAULT}", fieldList = "industryId")
        },
        comment = "股票")
public class Stock extends BaseDomain<Stock> implements FieldAccessPojo {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1767225600000"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, precision = 10, comment = "交易所代码")
    public String exchange;

    @Column(notNull = true, updatable = false, precision = 15, comment = "股票代码")
    public String code;

    @Column(notNull = true, precision = 130, comment = "股票简称")
    public String name;

    @Column(precision = 200, defaultValue = "''", comment = "公司全称")
    public String fullName;

    @Column(comment = "所属板块 id")
    public Long boardId;

    @Column(comment = "所属行业 id")
    public Long industryId;

    @Column(notNull = true, precision = 20, defaultValue = "'NORMAL'", comment = "在市状态")
    public StockStatus status;

    @Column(comment = "上市日期")
    public LocalDate listingDate;

    @Column(comment = "退市日期")
    public LocalDate delistingDate;

}
