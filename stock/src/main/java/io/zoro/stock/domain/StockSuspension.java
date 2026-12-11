package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.mapping.TextType;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 表示一条 **停牌/复牌记录** 的领域实体。
///
/// 映射到 `stock_db.stock_suspension`，将东方财富与百度的
/// 停复牌数据源合并到一张表。
///
/// ### 非持久化字段
/// `code` / `name` / `exchange` 不是数据库列。它们由 API 返回行填充，
/// 供插入语句的标量子查询解析 `stock_id` 使用。
///
/// ### 唯一键
/// `(source, stock_id, suspend_start_date)` 标识一次停牌事件：
/// 同一只股票可以多次停牌，但同一数据源不能为同一只股票和同一开始日期
/// 上报两条事件。该唯一索引让
/// [io.zoro.stock.dao.BaseDao#batchSaveWithOnConflictDoNothing] 可以安全地
/// 跳过重复的重新抓取。
///
/// @see SuspensionSource
@Table(name = "stock_suspension",
        indexes = {
                @Index(name = "${DEFAULT_VALUE}", unique = true,
                        fieldList = {"source", "stockId", "suspendStartDate"}),
        },
        comment = "停复牌信息")
public class StockSuspension extends BaseDomain<StockSuspension> {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1796825407291"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, precision = 20, comment = "数据来源")
    public SuspensionSource source;

    /// 插入前为 `null`，由 DAO 的标量子查询按 `(exchange, code)` 填充。
    @Column(notNull = true, updatable = false, comment = "股票 id")
    public @Nullable Long stockId;

    @Column(notNull = true, updatable = false, comment = "停牌开始日期")
    public LocalDate suspendStartDate;

    @Column(comment = "停牌截止日期")
    public @Nullable LocalDate suspendEndDate;

    @Column(comment = "复牌日期")
    public @Nullable LocalDate resumeDate;

    @Column(comment = "预计复牌日期")
    public @Nullable LocalDate expectedResumeDate;

    @Column(comment = "来源序号")
    public @Nullable Long sourceSequence;

    @Column(precision = 100, comment = "停牌期限")
    public @Nullable String suspendPeriod;

    @Mapping(type = TextType.class)
    @Column(comment = "停牌原因")
    public @Nullable String suspendReason;

    @Mapping(type = TextType.class)
    @Column(comment = "停牌事项说明")
    public @Nullable String suspendDescription;

    @Column(precision = 100, comment = "所属市场")
    public @Nullable String market;

    @Column(precision = 20, comment = "市场类型")
    public @Nullable String marketType;

    @Column(comment = "市值(元)")
    public @Nullable Long marketValue;

    @Column(comment = "公告日期")
    public @Nullable LocalDate announcementDate;

    @Column(precision = 20, comment = "公告时间")
    public @Nullable String announcementTime;

    @Column(precision = 20, comment = "证券类型")
    public @Nullable String securityType;

    @Column(precision = 10, comment = "是否跳过")
    public @Nullable String skipFlag;

    /*################################## non-column fields ##################################*/

    /// 股票代码，仅用于插入时定位 {@link #stockId}，不落库。
    public String code;

    /// 股票简称，仅用于构造记录，不落库。
    public String name;

    /// 交易所，仅用于插入时定位 {@link #stockId}，不落库。
    public Exchange exchange;

}
