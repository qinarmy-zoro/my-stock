package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.SuspensionSource;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 停复牌信息中的一行，合并东方财富与百度股市通两个来源。
///
/// 数据来源：
///
/// - 东方财富 `stock_tfp_em`（`source=EASTMONEY`）
/// - 百度股市通 `stock_calendar_suspend_baidu`（`source=BAIDU`）
///
/// 两个来源的字段不同，本类取并集；某个来源没有的字段保持 `null`。
public class AkSuspensionInfo {

    /// 数据来源，用于区分字段归属。
    ///
    /// 可选性：否，映射时必定赋值。
    public SuspensionSource source;

    /// 东方财富返回的序号。
    ///
    /// 官方列名：`序号`；官方类型：`int64`。
    /// 可选性：是，仅东方财富接口返回。
    public @Nullable Long sequence;

    /// 股票代码。
    ///
    /// 官方列名：`代码`（东方财富）、`股票代码`（百度）。
    /// 官方类型：`str`。可选性：否，两个接口都返回代码列。
    public String code;

    /// 股票简称。
    ///
    /// 官方列名：`名称`（东方财富）、`股票简称`（百度）。
    /// 官方类型：`str`。可选性：否，两个接口都返回简称列。
    public String name;

    /// 交易所代码。
    ///
    /// 官方列名：`交易所代码`；官方类型：`str`。例如百度返回的 `NQ`。
    /// 可选性：是，仅百度接口返回；已转换为 {@link Exchange}，无法对应时保持 `null`。
    public @Nullable Exchange exchangeCode;

    /// 停牌开始日期。
    ///
    /// 官方列名：`停牌时间`；官方类型：日期。
    /// 可选性：否，两个接口都返回该列；值可能为空。
    public @Nullable LocalDate suspendStartDate;

    /// 停牌截止日期。
    ///
    /// 官方列名：`停牌截止时间`；官方类型：日期。
    /// 可选性：是，仅东方财富接口返回。
    public @Nullable LocalDate suspendEndDate;

    /// 复牌日期（百度）。
    ///
    /// 官方列名：`复牌时间`；官方类型：日期；未复牌时为 `-`，映射为 `null`。
    /// 可选性：是，仅百度接口返回。
    public @Nullable LocalDate resumeDate;

    /// 预计复牌日期（东方财富）。
    ///
    /// 官方列名：`预计复牌时间`；官方类型：日期。
    /// 可选性：是，仅东方财富接口返回。
    public @Nullable LocalDate expectedResumeDate;

    /// 停牌期限描述（东方财富），例如 `停牌一天`、`连续停牌`。
    ///
    /// 官方列名：`停牌期限`；官方类型：`str`。
    /// 可选性：是，仅东方财富接口返回。
    public @Nullable String suspendPeriod;

    /// 停牌原因（东方财富）。
    ///
    /// 官方列名：`停牌原因`；官方类型：`str`。
    /// 可选性：是，仅东方财富接口返回。
    public @Nullable String suspendReason;

    /// 停牌事项说明（百度）。
    ///
    /// 官方列名：`停牌事项说明`；官方类型：`str`。
    /// 可选性：是，仅百度接口返回。
    public @Nullable String suspendDescription;

    /// 所属市场（东方财富），例如 `上交所主板`。
    ///
    /// 官方列名：`所属市场`；官方类型：`str`。
    /// 可选性：是，仅东方财富接口返回。
    public @Nullable String market;

    /// 市场类型（百度），例如 `ab`。
    ///
    /// 官方列名：`市场类型`；官方类型：`str`。
    /// 可选性：是，仅百度接口返回。
    public @Nullable String marketType;

    /// 市值（百度），单位：元。
    ///
    /// 官方列名：`市值`；官方类型：数值文本。
    /// 可选性：是，仅百度接口返回。
    public @Nullable Long marketValue;

    /// 公告日期（百度）。
    ///
    /// 官方列名：`公告日期`；官方类型：日期。
    /// 可选性：是，仅百度接口返回。
    public @Nullable LocalDate announcementDate;

    /// 公告时间（百度）。
    ///
    /// 官方列名：`公告时间`；官方类型：`str`；未披露时为 `--`。
    /// 可选性：是，仅百度接口返回。
    public @Nullable String announcementTime;

    /// 证券类型（百度），例如 `stock`。
    ///
    /// 官方列名：`证券类型`；官方类型：`str`。
    /// 可选性：是，仅百度接口返回。
    public @Nullable String securityType;

    /// 是否跳过（百度），原始值为 `1` / `0`。
    ///
    /// 官方列名：`是否跳过`；官方类型：`str`。
    /// 可选性：是，仅百度接口返回。
    public @Nullable String skip;

}
