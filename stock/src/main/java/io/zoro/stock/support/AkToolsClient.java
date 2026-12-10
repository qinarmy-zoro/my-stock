package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/// AKTools 公共 API 的 HTTP 客户端契约。
///
/// AKTools 把 akshare 函数暴露为 `GET /api/public/{function}`，响应是一个由扁平对象组成的
/// JSON 数组，对象的键是 akshare 原始中文列名。多数接口以 `List<Map<String, Object>>`
/// 原样承载这些行，不绑定具体实体：上游列名在 akshare 版本之间会变化，因此写入数据库前应使用
/// `AkToolsRowReader` 的容错读取方法；`stockList` 字段固定，单独返回强类型 `AkStockInfo`。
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

    /// 拉取指定交易日的停复牌信息，合并两个来源：
    ///
    /// - `stock_tfp_em`（东方财富，沪深 A 股）
    /// - `stock_calendar_suspend_baidu`（百度股市通，包含新三板等更广的市场）
    ///
    /// **功能**：返回该日期有停牌/复牌记录的股票、停牌期限/事项、所属市场及复牌时间。
    ///
    /// **注意事项**：
    /// - `date` 按 `yyyyMMdd` 传给上游；
    /// - 两个来源的字段不同，统一映射为 {@link AkSuspensionInfo}，用 `source` 区分来源；
    /// - 只返回该日期命中的记录，不复用其它日期的数据；
    /// - 停牌截止时间、复牌时间在连续停牌或尚未确定复牌日时可能为空。
    ///
    /// @param date 查询日期
    /// @return 停复牌记录，永不为 `null`；上游无记录时为空列表
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    List<AkSuspensionInfo> suspendedStocks(LocalDate date);

    /// 拉取单只股票的东方财富日线行情（akshare `stock_zh_a_hist_em`）。
    ///
    /// **功能**：按闭区间 `[startDate, endDate]` 返回日线的开高低收、成交量/额、振幅、
    /// 涨跌幅、涨跌额和换手率，并映射为 {@link AkDailyCandleInfo}。
    ///
    /// **注意事项**：
    /// - 上游接口已通过 AKTools `/api/interfaces` 确认存在；
    /// - `code` 传 6 位纯数字代码，不加市场前缀；
    /// - `exchange` 由调用方传入，解析每一行时校验代码前缀与它一致，不一致立即失败；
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

    /// 拉取单只股票的公司概况（akshare `stock_profile_cninfo`）。
    ///
    /// **功能**：返回公司名称、英文名称、曾用名、法人代表、注册资本、成立日期、上市日期、
    /// 官网、邮箱、电话、注册地址、办公地址、主营业务、经营范围等字段。
    ///
    /// **注意事项**：
    /// - 上游通常只返回一行；无数据时返回空列表，而不是抛异常；
    /// - 日期字段是字符串，需要转换时用 `AkToolsRowReader.date(row, "成立日期")`；
    /// - 列名与 akshare 版本相关，取值时请给出多个候选列名。
    ///
    /// @param code 6 位 A 股代码，不含市场前缀（该接口直接使用原始代码）
    /// @return 公司概况行，通常为 0 或 1 行，永不为 `null`
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    ///
    List<Map<String, Object>> companyProfile(String code);

    /// 拉取单只股票的 IPO 发行信息（akshare `stock_ipo_info`，新浪源）。
    ///
    /// **功能**：返回 `item` / `value` 两列的键值行，例如发行价、发行日期、发行数量等。
    ///
    /// **注意事项**：
    /// - 该接口返回的是键值对而非固定列，调用方需按 `item` 名称筛选后再读取 `value`；
    /// - `value` 是字符串，数值转换请使用 `AkToolsRowReader.decimal`；
    /// - 未上市或数据缺失的股票返回空，不会抛异常。
    ///
    /// @param code 6 位 A 股代码
    /// @return `item` / `value` 行列表，永不为 `null`
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    ///
    List<Map<String, Object>> stockIpoInfo(String code);

    /// 拉取单只股票的主营业务介绍（akshare `stock_zyjs_ths`）。
    ///
    /// **功能**：返回主营业务、产品类型、产品名称、经营范围等文本字段，供
    /// `stock_business` 落库。
    ///
    /// **注意事项**：
    /// - 同花顺源对部分股票没有数据，此时返回空列表；
    /// - 返回的是介绍文本，不包含按报告期拆分的收入构成（那属于 `businessSegment`）。
    ///
    /// @param code 6 位 A 股代码
    /// @return 主营业务行列表，永不为 `null`
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    ///
    List<Map<String, Object>> mainBusiness(String code);

    /// 拉取单只股票的主营业务构成（akshare `stock_zygc_em`）。
    ///
    /// **功能**：按报告期返回主营构成明细，包含分类类型、主营收入、收入比例、主营成本、
    /// 成本比例、主营利润、利润比例、毛利率等字段，供 `stock_business_segment` 落库。
    ///
    /// **注意事项**：
    /// - `code` 传 6 位纯数字代码，市场前缀由 `SyncConstants.marketPrefix` 自动补齐，
    ///   无法识别的代码在请求前抛 `IllegalArgumentException`；
    /// - 同一报告期会返回多行（按产品 / 地区 / 行业分类），落库前需按业务主键去重；
    /// - 比例字段是百分数文本，`AkToolsRowReader.decimal` 会去掉 `%` 后按原值返回，不会除以 100。
    ///
    /// @param code 6 位 A 股代码，不含市场前缀
    /// @return 主营构成行列表，永不为 `null`
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    ///
    List<Map<String, Object>> businessSegment(String code);

    /// 拉取单只股票的主要股东（akshare `stock_main_stock_holder`）。
    ///
    /// **功能**：按报告期返回股东名称、持股数量、持股比例、股本性质等字段。
    ///
    /// **注意事项**：
    /// - 股东名称为空或为占位符的行应在落库前跳过，`AkToolsRowReader.str` 对占位值返回 `null`；
    /// - 持股数量单位随上游而定，落库前需按业务约定统一（例如转换为万股）。
    ///
    /// @param code 6 位 A 股代码
    /// @return 主要股东行列表，永不为 `null`
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    ///
    List<Map<String, Object>> mainHolders(String code);

    /// 拉取全市场控股股东统计（akshare `stock_hold_control_cninfo`）。
    ///
    /// **功能**：按控制类型一次性返回全市场数据，每行自带证券代码，供按代码分组后落库。
    ///
    /// **注意事项**：
    /// - 该接口是**全市场**接口，不是按股票查询：每轮同步只应调用一次，再按 `证券代码`
    ///   分组，不要放进按股票循环；
    /// - `category` 只接受 `单独控制` / `实际控制人` / `一致行动人` / `家族控制` / `全部`；
    /// - `category` 不能为 `null`（内部用 `Map.of` 构造参数，`null` 会抛
    ///   `NullPointerException`）。
    ///
    /// @param category 控制类型，必须是上游支持的固定取值
    /// @return 全市场控股股东行，行内 `证券代码` 标识所属股票
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    ///
    List<Map<String, Object>> controlHolders(String category);

    /// 拉取单只股票的公告元数据（akshare `stock_zh_a_disclosure_report_cninfo`，巨潮源）。
    ///
    /// **功能**：按闭区间 `[startDate, endDate]` 返回公告标题、公告时间、公告链接、公告类型
    /// 等字段；当窗口结果达到 2500 行时判定为饱和，自动把窗口二分后递归查询，最后合并返回。
    ///
    /// **注意事项**：
    /// - 巨潮单次查询上限约 3000 行并会静默丢弃更早的记录，所以必须拆分窗口，否则会漏数据；
    /// - 二分到单日仍然饱和时无法继续拆分，该日数据可能被截断；
    /// - 递归只按日期拆分，不对结果去重或排序；
    /// - `code` 传 6 位纯数字代码，使用原始代码，不加市场前缀。
    ///
    /// @param code      6 位 A 股代码
    /// @param startDate 区间起始日（含）
    /// @param endDate   区间结束日（含）
    /// @return 合并后的公告行，永不为 `null`
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    ///
    List<Map<String, Object>> announcements(String code, LocalDate startDate, LocalDate endDate);

}
