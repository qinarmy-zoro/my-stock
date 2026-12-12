package io.zoro.stock.support;

import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.Source;
import org.jspecify.annotations.Nullable;

import java.time.LocalDate;

/// 巨潮资讯公告查询返回的一行。
///
/// 对应 `stock_zh_a_disclosure_report_cninfo` 的返回值。
public class AkDisclosureReportInfo {

    /// 数据来源，固定为 `CNINFO`。
    public Source source;

    /// 交易所，由股票代码推断。
    public Exchange exchange;

    /// 股票代码。
    ///
    /// 官方列名：`代码`。
    public String code;

    /// 股票简称。
    ///
    /// 官方列名：`简称`。
    public String name;

    /// 公告标题。
    ///
    /// 官方列名：`公告标题`。
    public String title;

    /// 公告日期。
    ///
    /// 官方列名：`公告时间`。
    public LocalDate announcementDate;

    /// 公告链接。
    ///
    /// 官方列名：`公告链接`。
    public String url;

    /// 下载公告 PDF 时响应头中的 Content-Type。
    ///
    /// 数据源本身不返回该字段，由下载阶段回填。
    public @Nullable String contentType;


    public LocalDate getAnnouncementDate() {
        return this.announcementDate;
    }


}
