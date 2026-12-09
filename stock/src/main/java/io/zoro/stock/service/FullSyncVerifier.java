package io.zoro.stock.service;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.*;
import io.zoro.stock.domain.*;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/// 全量数据完整性检查器。
///
/// 以 `stock` 表的股票总数为基准，统计公司档案、日线、主营、股东、公告各表覆盖的股票数，
/// 并汇总公告下载状态与日线日期范围。`complete=true` 的条件为：同步任务未在运行、
/// 公司档案与日线覆盖全部股票、公告 PDF 无待下载记录。
///
/// 统计全部通过各表 DAO 的聚合查询完成，不把明细行加载进内存。
@Component
public class FullSyncVerifier {

    private final StockDao stockDao;

    private final StockCompanyDao companyDao;

    private final StockCandleDao candleDao;

    private final StockBusinessDao businessDao;

    private final StockCapitalHoldingDao holdingDao;

    private final StockAnnouncementDao announcementDao;

    private final StockSyncService stockSyncService;

    private final TransactionTemplate transactionTemplate;

    public FullSyncVerifier(TransactionTemplate transactionTemplate, StockDao stockDao, StockCompanyDao companyDao,
                            StockCandleDao candleDao, StockBusinessDao businessDao,
                            StockCapitalHoldingDao holdingDao, StockAnnouncementDao announcementDao,
                            StockSyncService stockSyncService) {

        this.transactionTemplate = transactionTemplate;
        this.stockDao = stockDao;
        this.companyDao = companyDao;
        this.candleDao = candleDao;

        this.businessDao = businessDao;
        this.holdingDao = holdingDao;
        this.announcementDao = announcementDao;
        this.stockSyncService = stockSyncService;

    }

    public Map<String, Object> verify() {
        final Map<String, Object> report;
        report = new LinkedHashMap<>();

        final SyncSummary summary;
        summary = this.stockSyncService.lastSummary();
        final boolean running;
        running = summary != null && summary.running;

        report.put("syncRunning", running);

        if (summary != null) {
            report.put("lastTaskId", summary.taskId);
            report.put("lastFinishedTime", summary.finishedTime);
        }

        try {
            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, true,
                    _ -> fillCoverageReport(report, running));
        } catch (RuntimeException e) {
            report.put("complete", false);
            report.put("error", e.getMessage());
        }

        return report;
    }

    /// Collect table coverage and completeness into the report.
    ///
    /// @see FullSyncVerifier#verify
    private void fillCoverageReport(Map<String, Object> report, boolean running) {
        final long stocks;
        stocks = this.stockDao.rowCount(Stock.class);

        report.put("stockCount", stocks);

        final Map<String, Object> tables;
        tables = new LinkedHashMap<>();

        tables.put("company", coverage("公司档案", this.companyDao.rowCount(StockCompany.class),
                this.companyDao.countCoveredStocks(), stocks,
                () -> this.companyDao.querySampleMissingStockCodes(10)));
        tables.put("candle", coverage("日线", this.candleDao.rowCount(StockCandle.class),
                this.candleDao.countCoveredStocks(), stocks,
                () -> this.candleDao.querySampleMissingStockCodes(10)));
        tables.put("business", coverage("主营业务", this.businessDao.rowCount(StockBusiness.class),
                this.businessDao.countCoveredStocks(), stocks,
                () -> this.businessDao.querySampleMissingStockCodes(10)));
        tables.put("capital", coverage("股东", this.holdingDao.rowCount(StockCapitalHolding.class),
                this.holdingDao.countCoveredStocks(), stocks,
                () -> this.holdingDao.querySampleMissingStockCodes(10)));

        tables.put("announcement", coverage("公告元数据", this.announcementDao.rowCount(StockAnnouncement.class),
                this.announcementDao.countCoveredStocks(), stocks,
                () -> this.announcementDao.querySampleMissingStockCodes(10)));

        report.put("tables", tables);
        report.put("announcementStats", announcementStats());
        report.put("candleRange", candleRange());

        final long companyMissing;
        companyMissing = number(map(tables.get("company")).get("missingStocks"));

        final long candleMissing;
        candleMissing = number(map(tables.get("candle")).get("missingStocks"));

        final long pending;
        pending = number(map(report.get("announcementStats")).get("pending"));

        final boolean complete;
        complete = !running && stocks > 0
                && companyMissing == 0 && candleMissing == 0 && pending == 0;

        report.put("complete", complete);

        final String conclusion;
        if (complete) {
            conclusion = "全量数据已拉取完成";
        } else {
            conclusion = "尚未完成：公司缺失 " + companyMissing + "，日线缺失 " + candleMissing
                    + "，公告待下载 " + pending;
        }

        report.put("conclusion", conclusion);
    }

    /// 统计单表覆盖的股票数、缺失股票数与缺失代码样例。
    ///
    /// @see FullSyncVerifier#fillCoverageReport
    private Map<String, Object> coverage(String label, long rows, long covered, long stocks,
                                         Supplier<List<String>> missingSampler) {
        final Map<String, Object> item;
        item = new LinkedHashMap<>();

        item.put("label", label);
        item.put("rows", rows);
        item.put("coveredStocks", covered);
        item.put("missingStocks", Math.max(0L, stocks - covered));

        if (covered < stocks) {
            item.put("sampleMissingCodes", missingSampler.get());
        }

        return item;
    }

    /// @see FullSyncVerifier#fillCoverageReport
    private Map<String, Object> announcementStats() {
        final Map<String, Object> stats;
        stats = new LinkedHashMap<>();

        stats.put("pending", this.announcementDao.countAnnouncements(AnnouncementStatus.PENDING));
        stats.put("done", this.announcementDao.countAnnouncements(AnnouncementStatus.DONE));
        stats.put("failed", this.announcementDao.countAnnouncements(AnnouncementStatus.FAILED));
        stats.put("total", this.announcementDao.rowCount(StockAnnouncement.class));

        return stats;
    }

    /// @see FullSyncVerifier#fillCoverageReport
    private Map<String, Object> candleRange() {
        final Map<String, Object> range;
        range = new LinkedHashMap<>();

        final LocalDate min;
        min = this.candleDao.minCandleDate();
        final LocalDate max;
        max = this.candleDao.maxCandleDate();
        final String minText;
        minText = dateText(min);
        final String maxText;
        maxText = dateText(max);
        range.put("minTradeDate", minText);
        range.put("maxTradeDate", maxText);
        return range;
    }

    /// @see FullSyncVerifier#fillCoverageReport
    private static long number(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }

        return 0L;
    }

    /// @see FullSyncVerifier#candleRange
    private static @Nullable String dateText(@Nullable LocalDate date) {
        if (date == null) {
            return null;
        }

        return date.toString();
    }

    /// @see FullSyncVerifier#fillCoverageReport
    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return (Map<String, Object>) value;
    }
}
