package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.mapping.TextType;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// Domain entity representing a **company profile** (one row per stock).
///
/// Maps to `stock_db.stock_company` with a unique index on `stock_id`.
/// Source: AKShare `stock_profile_cninfo`.
///
/// Long text columns (`main_business`, `business_scope`, `company_intro`) use
/// `TextType`, so PostgreSQL stores them as `text` instead of a bounded `varchar`.
///
/// @see Stock
@Table(name = "stock_company",
        indexes = @Index(name = "${DEFAULT_VALUE}", unique = true, fieldList = "stockId"),
        comment = "公司信息")
public class StockCompany extends BaseDomain<StockCompany> {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1796825407291"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, comment = "股票 id")
    public long stockId;

    @Column(precision = 200, comment = "公司全称")
    public String fullName;

    @Column(precision = 200, comment = "英文名称")
    public String englishName;

    @Column(precision = 200, comment = "曾用名称")
    public @Nullable String usedName;

    @Column(precision = 100, comment = "法人代表")
    public @Nullable String legalRepresentative;

    @Column(precision = 50, comment = "注册资金")
    public @Nullable String registeredCapital;

    @Column(comment = "成立日期")
    public @Nullable LocalDate establishmentDate;

    @Column(comment = "上市日期")
    public @Nullable LocalDate listingDate;

    @Mapping(type = TextType.class)
    @Column(comment = "官方网站")
    public @Nullable String website;

    @Column(precision = 200, comment = "电子邮箱")
    public @Nullable String email;

    @Column(precision = 100, comment = "联系电话")
    public @Nullable String phone;

    @Column(precision = 100, comment = "传真")
    public @Nullable String fax;

    @Mapping(type = TextType.class)
    @Column(comment = "注册地址")
    public @Nullable String registeredAddress;

    @Mapping(type = TextType.class)
    @Column(comment = "办公地址")
    public @Nullable String officeAddress;

    @Column(precision = 20, comment = "邮政编码")
    public @Nullable String postalCode;

    @Mapping(type = TextType.class)
    @Column(comment = "主营业务")
    public @Nullable String mainBusiness;

    @Mapping(type = TextType.class)
    @Column(comment = "经营范围")
    public @Nullable String businessScope;

    @Mapping(type = TextType.class)
    @Column(comment = "机构简介")
    public @Nullable String companyIntro;

    @Column(precision = 30, defaultValue = "'CNINFO'", comment = "数据来源")
    public @Nullable String source;
}
