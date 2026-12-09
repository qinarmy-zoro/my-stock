package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// AKShare 沪深京股票列表接口返回的一行股票信息。
///
/// 数据来源是三个交易所列表接口的并集：
///
/// - `stock_info_sh_name_code`（上交所，`symbol` 取 `主板A股` / `科创板`）
/// - `stock_info_sz_name_code`（深交所，`symbol` 取 `A股列表`）
/// - `stock_info_bj_name_code`（北交所）
///
/// 官方文档：[股票列表-A股](https://akshare.akfamily.xyz/data/stock/stock_issue.html)
/// 以及同页的“股票列表-上证 / 深证 / 北证”章节。三个接口的列并不完全一致，
/// 本类取并集；某个交易所没有的列保持 `null`，未知列在映射时直接忽略。
public class AkStockInfo {

    /// 股票代码，例如 `000001`、`600000`、`830799`。
    ///
    /// 官方列名：`证券代码`（上交所/北交所）、`A股代码`（深交所）。
    /// 官方类型：`str`。保留字符串形式以保住前导零。
    /// 可选性：否，三个接口都返回代码列。
    public String code;

    /// 股票简称，例如 `平安银行`、`万  科Ａ`。
    ///
    /// 官方列名：`证券简称`（上交所/北交所）、`A股简称`（深交所）。
    /// 官方类型：`str`。上游可能保留名称中的全角空格，本类不做清洗。
    /// 可选性：否，三个接口都返回简称列。
    public String name;

    /// 交易所；由数据来源接口决定，不是 AKShare 输出列。
    ///
    /// 上交所接口固定为 `SH`，深交所固定为 `SZ`，北交所固定为 `BJ`。
    /// 可选性：否，三组接口各自对应一个交易所，映射时必定赋值。
    public Exchange exchange;

    /// 证券全称。
    ///
    /// 官方列名：`证券全称`。官方类型：`str`。
    /// 可选性：是，仅上交所接口返回。
    public @Nullable String securityFullName;

    /// 公司简称。
    ///
    /// 官方列名：`公司简称`。官方类型：`str`。
    /// 可选性：是，仅上交所接口返回。
    public @Nullable String companyShortName;

    /// 公司全称。
    ///
    /// 官方列名：`公司全称`。官方类型：`str`。
    /// 可选性：是，仅上交所接口返回。
    public @Nullable String companyFullName;

    /// 所属板块，例如 `主板`、`创业板`。
    ///
    /// 官方列名：`板块`。官方类型：`str`。
    /// 可选性：是，仅深交所接口返回。
    public @Nullable String board;

    /// 上市日期。
    ///
    /// 官方列名：`上市日期`（上交所/北交所）、`A股上市日期`（深交所）。
    /// 官方类型：上交所/北交所为 `object`，深交所为 `str`；本类统一为 `LocalDate`。
    /// 可选性：否，三个接口都返回上市日期列；个别股票的值可能为空。
    public @Nullable LocalDate listingDate;

    /// 总股本，单位：股。
    ///
    /// 官方列名：`总股本`（北交所）、`A股总股本`（深交所）。
    /// 官方类型：北交所为 `int64`，深交所为带千分位逗号的 `str`；本类统一为 `Long`。
    /// 可选性：是，仅深交所/北交所接口返回。
    public @Nullable Long totalShares;

    /// 流通股本，单位：股。
    ///
    /// 官方列名：`流通股本`（北交所）、`A股流通股本`（深交所）。
    /// 官方类型：北交所为 `int64`，深交所为带千分位逗号的 `str`；本类统一为 `Long`。
    /// 可选性：是，仅深交所/北交所接口返回。
    public @Nullable Long floatingShares;

    /// 所属行业。
    ///
    /// 官方列名：`所属行业`。官方类型：`str`。
    /// 可选性：是，仅深交所/北交所接口返回。
    public @Nullable String industry;

    /// 所在地区。
    ///
    /// 官方列名：`地区`。官方类型：`str`。
    /// 可选性：是，仅北交所接口返回。
    public @Nullable String area;

    /// 报告日期。
    ///
    /// 官方列名：`报告日期`。官方类型：`object`；本类统一为 `LocalDate`。
    /// 可选性：是，仅北交所接口返回。
    public @Nullable LocalDate reportDate;
}
