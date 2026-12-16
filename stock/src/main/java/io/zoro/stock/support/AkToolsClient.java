package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;

import java.time.LocalDate;
import java.util.List;

/// AKTools 公共 API 的 HTTP 客户端契约。
///
/// AKTools 把 akshare 函数暴露为 `GET /api/public/{function}`，响应是一个由扁平对象组成的
/// JSON 数组，对象的键是 akshare 原始中文列名。客户端在内部用 `AkToolsRowReader` 做容错读取，
/// 对外返回强类型 POJO，调用方不直接接触上游中文列名。
///
/// ## 新增接口前必须核对
///
/// **新增任何需要访问 AKTools API 的接口或方法前，必须先访问 `/api/interfaces`，从返回值中
/// 确认目标接口的 `name` 与 `title` 存在，再按该接口实现；不得凭 akshare 函数名直接假设
/// `/api/public/{function}` 可用。**
///
/// `/api/interfaces` 返回 AKTools 当前暴露的全部接口清单，未出现在清单中的接口视为不可用。
///
/// ## 实现约定
/// - 实例由 Spring 以 `akToolsClient` 名称注册，通过构造器注入使用；调用方只依赖本接口。
/// - 所有实例方法都受两级限流：并发上限 `stock.aktools.concurrency`，两次请求最小间隔
///   `stock.aktools.request-interval-ms`。
/// - 瞬时失败（HTTP 5xx、IO 异常）最多尝试 4 次（含首次），退避从 1 秒开始翻倍；
///   HTTP 429 是行情源限流，不重试，直接抛出 `AkToolsRateLimitException` 并停止本轮同步；
///   其余 4xx 立即失败。
/// - 除限流状态外无共享可变数据，实例可被多个线程并发调用。
/// - URL 拼装、限流、重试、JSON 解析等传输细节由实现类内部收口，不暴露在契约上；
///   调用方只看到自己要用的业务方法。
///
/// ## 示例
/// ```java
/// List<AkStockInfo> rows = client.stockList();
/// for (AkStockInfo row : rows) {
///     String code = row.code;
/// }
/// ```
///
/// ## 注意事项
/// - 返回的行只做原样透传，不做字段校验、去重或排序；缺列时对应读取方法返回 `null`。
/// - 上游对部分接口有行数上限并会静默截断，批量拉取时应按接口说明拆分时间窗口。
/// - 所有传输失败最终以 `AkToolsException` 抛出，调用方不应依赖底层 `IOException`。
public interface AkToolsClient {

    /*################################## business api ##################################*/

    /// 拉取全市场 A 股列表，合并三个交易所列表接口：
    ///
    /// - `stock_info_sh_name_code`（上交所，`主板A股` + `科创板`）
    /// - `stock_info_sz_name_code`（深交所，`A股列表`）
    /// - `stock_info_bj_name_code`（北交所）
    ///
    /// **功能**：一次返回沪深京全部 A 股，是整条同步流水线的入口数据。每个交易所的行
    /// 解析为 {@link AkStockInfo}；三个接口的列取并集，某交易所没有的列保持 `null`。
    ///
    /// **注意事项**：
    /// - 该调用返回约五千行，只应在每轮同步开始时调用一次，不要放进按股票循环内；
    /// - `exchange` 由实际调用的交易所接口决定，必定非空，不依赖代码前缀推导；
    /// - 各字段的可选性、官方列名和类型见 {@link AkStockInfo} 的字段注释；
    /// - 映射只读取已知列，未知列会被忽略，AKShare 新增列不会导致解析失败。
    ///
    /// @return 股票列表，永不为 `null`；上游返回空数组时为空列表
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    ///
    List<AkStockInfo> stockList();

    /// 拉取沪深交易所终止上市股票。
    ///
    /// 合并两个官方接口：
    ///
    /// - `stock_info_sh_delist`（上交所，`symbol=全部`）
    /// - `stock_info_sz_delist`（深交所，`symbol=终止上市公司`）
    ///
    /// **注意事项**：
    /// - 两个交易所的列名不同，统一映射为 {@link AkDelistedStockInfo}；
    /// - 上交所的退市日期列叫 `暂停上市日期`，深交所叫 `终止上市日期`，映射后统一为 `delistingDate`；
    /// - 未知列会被忽略。
    ///
    /// @return 终止上市公司列表，永不为 `null`；上游返回空数组时为空列表
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    List<AkDelistedStockInfo> delistedStocks();

    /// 拉取指定交易日的停复牌信息，数据来源为东方财富 `stock_tfp_em`。
    ///
    /// **功能**：返回该日期有停牌/复牌记录的股票、停牌期限/原因、所属市场、
    /// 停牌截止日期和预计复牌日期。
    ///
    /// **注意事项**：
    /// - `date` 按 `yyyyMMdd` 传给上游；
    /// - 只返回该日期命中的记录，不复用其它日期的数据；
    /// - `停牌截止时间` 和 `预计复牌时间` 在连续停牌或尚未确定复牌日时可能为空；
    /// - 映射字段见 {@link AkSuspensionInfo}。
    ///
    /// @param date 查询日期
    /// @return 停复牌记录，永不为 `null`；上游无记录时为空列表
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    List<AkSuspensionInfo> suspendedStocks(LocalDate date);

    /// 拉取单只股票的不复权日线行情。
    ///
    /// **功能**：优先调用东方财富 `stock_zh_a_hist_em`；触发限流时改用腾讯
    /// `stock_zh_a_hist_tx`。按闭区间 `[startDate, endDate]` 返回日线的开高低收、
    /// 成交量/额、振幅、涨跌幅、涨跌额和换手率，并映射为 {@link AkDailyCandleInfo}。
    ///
    /// **注意事项**：
    /// - 上游接口已通过 AKTools `/api/interfaces` 确认存在；
    /// - `code` 传 6 位纯数字代码，不加市场前缀；
    /// - `exchange` 由调用方传入，解析每一行时校验代码前缀与它一致，不一致立即失败；
    /// - 返回的 {@link AkDailyCandleInfo#source} 标识实际数据源；
    /// - 固定返回不复权数据，即每个交易日的真实成交价；
    /// - 东财接口有频率限制，批量拉取应控制并发和调用量。
    ///
    /// @param exchange 预期交易所
    /// @param code 6 位 A 股代码
    /// @param startDate 区间起始日（含）
    /// @param endDate 区间结束日（含）
    /// @return 日线行列表，按上游顺序返回，可能为空但永不为 `null`
    /// @throws IllegalArgumentException 代码前缀与 `exchange` 不一致时抛出
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    List<AkDailyCandleInfo> dailyCandles(Exchange exchange, String code,
                                         LocalDate startDate, LocalDate endDate);

    /// 拉取单只股票的信息披露公告（akshare `stock_zh_a_disclosure_report_cninfo`，巨潮源）。
    ///
    /// **功能**：按日期区间返回公告标题、公告日期、公告链接，并映射为
    /// {@link AkDisclosureReportInfo}；数据来源固定为 `CNINFO`，交易所由代码推断。
    ///
    /// **参数说明**：
    /// - `code`：6 位 A 股代码，不加市场前缀；
    /// - `market`：`沪深京` / `港股` / `三板` / `基金` / `债券` / `监管` / `预披露`；
    /// - `keyword`：公告标题关键词，可为空字符串；
    /// - `category`：公告类型，可为空字符串，表示全部类型；
    /// - `startDate` / `endDate`：公告日期闭区间。
    ///
    /// **注意事项**：
    /// - 上游单次查询有行数上限，日期区间过大会被静默截断；
    /// - 返回行可能重复，落库前应按业务唯一键去重；
    /// - 公告链接通常指向巨潮详情页或 PDF，需要调用方另行下载。
    ///
    /// @param exchange 交易所，用于映射结果
    /// @param code 6 位 A 股代码
    /// @param market 市场类型
    /// @param keyword 标题关键词，可为空字符串
    /// @param category 公告类型，可为空字符串
    /// @param startDate 公告日期起始日（含）
    /// @param endDate 公告日期结束日（含）
    /// @return 公告行列表，永不为 `null`；上游无记录时为空列表
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    List<AkDisclosureReportInfo> disclosureReports(Exchange exchange, String code,
                                                   String market, String keyword, String category,
                                                   LocalDate startDate, LocalDate endDate);

}
