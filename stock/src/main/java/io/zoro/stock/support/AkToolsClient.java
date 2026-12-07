package io.zoro.stock.support;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/// AKTools 公共 API 的 HTTP 客户端契约。
///
/// AKTools 把 akshare 函数暴露为 `GET /api/public/{function}`，响应是一个由扁平对象组成的
/// JSON 数组，对象的键是 akshare 原始中文列名。本接口以 `List<Map<String, Object>>` 原样
/// 承载这些行，不绑定具体实体：上游列名在 akshare 版本之间会变化，因此写入数据库前应使用
/// `AkToolsRowReader` 的容错读取方法。
///
/// ## 实现约定
/// - 实例由 Spring 以 `akToolsClient` 名称注册，通过构造器注入使用；调用方只依赖本接口。
/// - 所有实例方法都受两级限流：并发上限 `stock.aktools.concurrency`，两次请求最小间隔
///   `stock.aktools.request-interval-ms`。
/// - 瞬时失败（HTTP 5xx、429、IO 异常）最多尝试 4 次（含首次），退避从 1 秒开始翻倍；
///   其余 4xx 立即失败。
/// - 除限流状态外无共享可变数据，实例可被多个线程并发调用。
///
/// ## 示例
/// ```java
/// List<Map<String, Object>> rows = client.stockList();
/// for (Map<String, Object> row : rows) {
///     String code = AkToolsRowReader.str(row, "code", "股票代码", "证券代码");
/// }
/// ```
///
/// ## 注意事项
/// - 返回的行只做原样透传，不做字段校验、去重或排序；缺列时对应读取方法返回 `null`。
/// - 上游对部分接口有行数上限并会静默截断，批量拉取时应按接口说明拆分时间窗口。
/// - 所有传输失败最终以 `AkToolsException` 抛出，调用方不应依赖底层 `IOException`。
public interface AkToolsClient {

    /*################################## business api ##################################*/

    /// 拉取全市场 A 股代码与简称列表（akshare `stock_info_a_code_name`）。
    ///
    /// **功能**：一次请求返回沪深京全部 A 股，是整条同步流水线的入口数据。
    ///
    /// **注意事项**：
    /// - 该调用返回约五千行，只应在每轮同步开始时调用一次，不要放进按股票循环内；
    /// - 行内至少包含代码与简称，但列名可能是 `code` / `股票代码` / `证券代码`，
    ///   读取时请使用 `AkToolsRowReader.str(row, "code", "股票代码", "证券代码")` 容错。
    ///
    /// @return 股票行列表，永不为 `null`；上游返回空数组时为空列表
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    List<Map<String, Object>> stockList();

    /// 拉取单只股票的日线前复权行情（akshare `stock_zh_a_hist_tx`）。
    ///
    /// **功能**：按闭区间 `[startDate, endDate]` 返回腾讯源的日 K 数据，字段包含日期、开盘、
    /// 最高、最低、收盘、成交量、成交额等，供增量行情同步使用。
    ///
    /// **注意事项**：
    /// - `code` 传 6 位纯数字代码，市场前缀由 `SyncConstants.marketPrefix` 自动补齐；
    ///   无法识别的代码会在发起请求前抛 `IllegalArgumentException`，不会落到 `AkToolsException`；
    /// - 之所以用腾讯源而不是东财 `stock_zh_a_hist_em`：东财在数百次调用后会按 IP 限流，
    ///   全市场同步会被直接阻断；
    /// - 起始日晚于结束日时上游返回空数组，不视为错误。
    ///
    /// @param code 6 位 A 股代码，不含市场前缀
    /// @param startDate 区间起始日（含）
    /// @param endDate 区间结束日（含）
    /// @return 日线行列表，按上游顺序返回，可能为空但永不为 `null`
    /// @throws AkToolsException 重试耗尽或上游返回非 JSON / 非数组载荷时抛出
    List<Map<String, Object>> dailyCandle(String code, LocalDate startDate, LocalDate endDate);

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
    List<Map<String, Object>> announcements(String code, LocalDate startDate, LocalDate endDate);

    /*################################## transport ##################################*/

    /// 执行一次原始 GET 请求，把响应解析为扁平对象数组。
    ///
    /// **功能**：本接口所有业务方法的公共底座，也用于接入尚未封装的新 akshare 接口。
    ///
    /// **注意事项**：
    /// - `apiName` 是相对路径（如 `stock_info_a_code_name`），不要包含 `/api/public` 前缀；
    /// - `query` 允许为 `null` 或空 Map，表示无查询参数；键和值都会按 UTF-8 做 URL 编码，
    ///   值为 `null` 的参数会被跳过；
    /// - 响应体为空白时按空列表处理；非 JSON 或非数组载荷会抛 `AkToolsException`；
    /// - 本方法受并发限流与重试策略约束，重试语义见类文档。
    ///
    /// @param apiName akshare 接口名（相对路径）
    /// @param query 查询参数，可为 `null`
    /// @return 解析后的行列表，永不为 `null`
    /// @throws AkToolsException 上游返回不可重试状态码、重试耗尽或载荷无法解析时抛出
    List<Map<String, Object>> getArray(String apiName, Map<String, Object> query);

}
