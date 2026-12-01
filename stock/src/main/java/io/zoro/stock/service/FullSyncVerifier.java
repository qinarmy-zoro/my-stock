package io.zoro.stock.service;

import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/// 全量数据完整性检查器。
///
/// <p>以 `stock` 表的股票总数为基准，统计公司档案、日线、主营、股东、公告各表覆盖的股票数，
/// 并汇总公告下载状态与日线日期范围。`complete=true` 的条件为：同步任务未在运行、
/// 公司档案与日线覆盖全部股票、公告 PDF 无待下载记录。</p>
///
/// <p>面向人工核对，使用只读 JDBC 查询，避免把数百万行公告加载进内存。</p>
@Component
public class FullSyncVerifier {

    private final DataSource dataSource;

    private final StockSyncService stockSyncService;

    public FullSyncVerifier(DataSource dataSource, StockSyncService stockSyncService) {
        this.dataSource = dataSource;
        this.stockSyncService = stockSyncService;
    }

    public Map<String, Object> verify() {
        final Map<String, Object> report = new LinkedHashMap<>();
        final SyncSummary summary = this.stockSyncService.lastSummary();
        final boolean running = summary != null && summary.running;
        report.put("syncRunning", running);
        if (summary != null) {
            report.put("lastTaskId", summary.taskId);
            report.put("lastFinishedTime", summary.finishedTime);
        }
        try (Connection conn = this.dataSource.getConnection()) {
            final long stocks = scalar(conn, "select count(*) from stock");
            report.put("stockCount", stocks);
            final Map<String, Object> tables = new LinkedHashMap<>();
            tables.put("company", coverage(conn, stocks, "stock_company", "公司档案"));
            tables.put("candle", coverage(conn, stocks, "stock_candle", "日线"));
            tables.put("business", coverage(conn, stocks, "stock_business", "主营业务"));
            tables.put("capital", coverage(conn, stocks, "stock_capital_holding", "股东"));
            tables.put("announcement", coverage(conn, stocks, "stock_announcement", "公告元数据"));
            report.put("tables", tables);
            report.put("announcementStats", announcementStats(conn));
            report.put("candleRange", candleRange(conn));

            final long companyMissing = number(map(tables.get("company")).get("missingStocks"));
            final long candleMissing = number(map(tables.get("candle")).get("missingStocks"));
            final long pending = number(map(report.get("announcementStats")).get("pending"));
            final boolean complete = !running && stocks > 0
                    && companyMissing == 0 && candleMissing == 0 && pending == 0;
            report.put("complete", complete);
            report.put("conclusion", complete
                    ? "全量数据已拉取完成"
                    : "尚未完成：公司缺失 " + companyMissing + "，日线缺失 " + candleMissing
                      + "，公告待下载 " + pending);
        } catch (SQLException e) {
            report.put("complete", false);
            report.put("error", e.getMessage());
        }
        return report;
    }

    /// 统计单表覆盖的股票数、缺失股票数与缺失代码样例。
    private static Map<String, Object> coverage(Connection conn, long stocks, String table, String label)
            throws SQLException {
        final Map<String, Object> item = new LinkedHashMap<>();
        item.put("label", label);
        item.put("rows", scalar(conn, "select count(*) from " + table));
        final long covered = scalar(conn, "select count(distinct stock_id) from " + table);
        item.put("coveredStocks", covered);
        item.put("missingStocks", Math.max(0L, stocks - covered));
        if (covered < stocks) {
            item.put("sampleMissingCodes", strings(conn, "select s.code from stock s where not exists"
                    + " (select 1 from " + table + " x where x.stock_id = s.id) order by s.code limit 10"));
        }
        return item;
    }

    private static Map<String, Object> announcementStats(Connection conn) throws SQLException {
        final Map<String, Object> stats = new LinkedHashMap<>();
        long total = 0;
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(
                     "select download_status, count(*) from stock_announcement group by download_status")) {
            while (rs.next()) {
                final String status = rs.getString(1);
                final long count = rs.getLong(2);
                stats.put(status == null ? "unknown" : status.toLowerCase(), count);
                total += count;
            }
        }
        stats.put("total", total);
        stats.putIfAbsent("pending", 0L);
        stats.putIfAbsent("done", 0L);
        stats.putIfAbsent("failed", 0L);
        return stats;
    }

    private static Map<String, Object> candleRange(Connection conn) throws SQLException {
        final Map<String, Object> range = new LinkedHashMap<>();
        try (Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("select min(trade_date), max(trade_date) from stock_candle")) {
            if (rs.next()) {
                range.put("minTradeDate", rs.getDate(1) == null ? null : rs.getDate(1).toString());
                range.put("maxTradeDate", rs.getDate(2) == null ? null : rs.getDate(2).toString());
            }
        }
        return range;
    }

    private static long scalar(Connection conn, String sql) throws SQLException {
        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            return rs.next() ? rs.getLong(1) : 0L;
        }
    }

    private static List<String> strings(Connection conn, String sql) throws SQLException {
        final List<String> values = new ArrayList<>();
        try (Statement stmt = conn.createStatement(); ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                values.add(rs.getString(1));
            }
        }
        return values;
    }

    private static long number(Object value) {
        return value instanceof Number number ? number.longValue() : 0L;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }

}
