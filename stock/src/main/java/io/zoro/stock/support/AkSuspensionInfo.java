package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.SuspensionSource;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;
import java.util.Objects;

/// 停复牌信息中的一行，数据来自东方财富 `stock_tfp_em`。
///
/// 每个字段对应接口返回的一列；上游没有返回或无法解析时保持 `null`。
public class AkSuspensionInfo {

    /// 数据来源，当前固定为 `EASTMONEY`。
    public SuspensionSource source;

    /// 东方财富返回的序号。
    ///
    /// 官方列名：`序号`；官方类型：`int64`。
    /// 可选性：是，仅东方财富接口返回。
    public @Nullable Long sequence;

    /// 股票代码。
    ///
    /// 官方列名：`代码`；官方类型：`str`。可选性：否，接口固定返回。
    public String code;

    /// 股票简称。
    ///
    /// 官方列名：`名称`；官方类型：`str`。可选性：否，接口固定返回。
    public String name;

    /// 交易所代码。
    ///
    /// 由东方财富 `所属市场` 推断；无法对应时保持 `null`。
    public @Nullable Exchange exchange;

    /// 停牌开始日期。
    ///
    /// 官方列名：`停牌时间`；官方类型：日期；上游可能返回空值。
    public @Nullable LocalDate suspendStartDate;

    /// 停牌截止日期。
    ///
    /// 官方列名：`停牌截止时间`；官方类型：日期。
    /// 可选性：是，仅东方财富接口返回。
    public @Nullable LocalDate suspendEndDate;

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

    /// 所属市场（东方财富），例如 `上交所主板`。
    ///
    /// 官方列名：`所属市场`；官方类型：`str`。
    /// 可选性：是，仅东方财富接口返回。
    public @Nullable String market;


    long getSequenceForSort() {
        Long value = this.sequence;
        return value == null ? 0L : value;
    }

    /// 同一来源、交易所、代码和停牌开始日期视为同一条记录。
    @Override
    public boolean equals(Object obj) {
        final boolean match;
        if (obj == this) {
            match = true;
        } else if (obj instanceof AkSuspensionInfo other) {
            match = this.source == other.source
                    && this.exchange == other.exchange
                    && Objects.equals(this.code, other.code)
                    && Objects.equals(this.suspendStartDate, other.suspendStartDate);
        } else {
            match = false;
        }

        return match;
    }

    /// @see AkSuspensionInfo#equals
    @Override
    public int hashCode() {
        return Objects.hash(this.source, this.exchange, this.code, this.suspendStartDate);
    }

}
