package io.zoro.stock.domain;

import io.army.annotation.*;
import io.army.generator.snowflake.Snowflake8Generator;
import io.army.mapping.TextType;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// Domain entity representing one **suspension/resumption record**.
///
/// Maps to `stock_db.stock_suspension`, merging the Eastmoney and Baidu
/// suspension feeds into one table.
///
/// ### Unique key
/// `(source, code, suspend_start_date)` identifies one suspension event:
/// the same stock may suspend multiple times, but the same source cannot report
/// two events for the same code and start date. The unique index lets
/// [io.zoro.stock.dao.BaseDao#batchSaveWithOnConflictIgnore] skip duplicate
/// re-fetches safely.
///
/// @see SuspensionSource
@Table(name = "stock_suspension",
        indexes = {
                @Index(name = "${DEFAULT_VALUE}", unique = true,
                        fieldList = {"source", "code", "suspendStartDate"}),
        },
        comment = "停复牌信息")
public class StockSuspension extends BaseDomain<StockSuspension> {

    @Generator(value = SNOWFLAKE8, params = @Param(name = Snowflake8Generator.START_TIME, value = "1796825407291"))
    @Column
    public long id;

    @Column(notNull = true, updatable = false, precision = 20, comment = "数据来源")
    public SuspensionSource source;

    @Column(notNull = true, updatable = false, precision = 20, comment = "股票代码")
    public String code;

    @Column(notNull = true, precision = 130, comment = "股票简称")
    public String name;

    @Column(precision = 20, comment = "交易所代码")
    public @Nullable String exchangeCode;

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

}
