package io.zoro.stock.domain;

import io.army.annotation.Column;
import io.army.annotation.Generator;
import io.army.annotation.Index;
import io.army.annotation.Param;
import io.army.annotation.Table;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.pojo.FieldAccessPojo;

import java.time.LocalDate;

/// Domain entity representing a **company profile** (one row per stock).
///
/// <p>Maps to `stock_db.stock_company` with a unique index on `stock_id`.
/// Source: AKShare `stock_profile_cninfo`.</p>
///
/// <p>Text columns (`main_business`, `business_scope`, `company_intro`) intentionally omit
/// `precision`, which makes Army emit an unbounded `varchar` on PostgreSQL.</p>
///
/// @see Stock
@Table(name = "stock_company", catalog = "postgres", schema = "stock_db",
        indexes = @Index(name = "${DEFAULT}", unique = true, fieldList = "stockId"),
        comment = "公司信息")
public class StockCompany extends BaseDomain<StockCompany> implements FieldAccessPojo {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1767227600000"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "股票 id")
    public long stockId;

    @Column(precision = 200, comment = "公司全称")
    public String fullName;

    @Column(precision = 200, comment = "英文名称")
    public String englishName;

    @Column(precision = 200, comment = "曾用名称")
    public String usedName;

    @Column(precision = 100, comment = "法人代表")
    public String legalRepresentative;

    @Column(precision = 50, comment = "注册资金")
    public String registeredCapital;

    @Column(comment = "成立日期")
    public LocalDate establishmentDate;

    @Column(comment = "上市日期")
    public LocalDate listingDate;

    @Column(precision = 300, comment = "官方网站")
    public String website;

    @Column(precision = 200, comment = "电子邮箱")
    public String email;

    @Column(precision = 100, comment = "联系电话")
    public String phone;

    @Column(precision = 100, comment = "传真")
    public String fax;

    @Column(precision = 500, comment = "注册地址")
    public String registeredAddress;

    @Column(precision = 500, comment = "办公地址")
    public String officeAddress;

    @Column(precision = 20, comment = "邮政编码")
    public String postalCode;

    @Column(comment = "主营业务")
    public String mainBusiness;

    @Column(comment = "经营范围")
    public String businessScope;

    @Column(comment = "机构简介")
    public String companyIntro;

    @Column(precision = 30, defaultValue = "'CNINFO'", comment = "数据来源")
    public String source;

}
