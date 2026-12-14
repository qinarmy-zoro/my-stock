package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.zoro.stock.dao.StockDisclosureDao;
import io.zoro.stock.domain.PullType;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockDisclosure;
import io.zoro.stock.domain.StockDisclosureDownloadRecord;
import io.zoro.stock.service.*;
import io.zoro.stock.support.AkDisclosureReportInfo;
import io.zoro.stock.support.AkToolsClient;
import io.zoro.stock.support.DisclosureFileStore;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/// 按股票增量同步信息披露公告。
@Service("stockDisclosureService")
public class StockDisclosureServiceImpl extends ArmyBaseService implements StockDisclosureService {

    private static final Logger LOG = LoggerFactory.getLogger(StockDisclosureServiceImpl.class);


    private static final String MARKET = "沪深京";

    private final StockService stockService;

    private final StockDisclosureDao disclosureDao;

    private final StockDisclosureDownloadRecordService downloadRecordService;

    private final DataPullLogService dataPullLogService;

    private final AkToolsClient akToolsClient;

    private final DisclosureFileStore disclosureFileStore;

    private final StockDisclosurePullLogService disclosurePullLogService;

    public StockDisclosureServiceImpl(TransactionTemplate transactionTemplate,
                                      StockService stockService, StockDisclosureDao disclosureDao,
                                      StockDisclosureDownloadRecordService downloadRecordService,
                                      DataPullLogService dataPullLogService,
                                      AkToolsClient akToolsClient,
                                      DisclosureFileStore disclosureFileStore,
                                      StockDisclosurePullLogService disclosurePullLogService) {
        super(transactionTemplate);

        this.stockService = stockService;
        this.disclosureDao = disclosureDao;
        this.downloadRecordService = downloadRecordService;
        this.dataPullLogService = dataPullLogService;
        this.akToolsClient = akToolsClient;
        this.disclosureFileStore = disclosureFileStore;
        this.disclosurePullLogService = disclosurePullLogService;
    }


    @Transactional(propagation = Propagation.NEVER)
    @Override
    public void syncDisclosures() {
        final LocalDate today;
        today = LocalDate.now();

        if (this.dataPullLogService.notNeedPull(today, PullType.ANNOUNCEMENT)) {
            return;
        }

        final List<Stock> stocks;
        stocks = this.stockService.queryStockForSyncData();

        for (Stock stock : stocks) {
            syncOneStock(stock, today);
        } // loop

        this.dataPullLogService.savePullLogIfNeed(today, PullType.ANNOUNCEMENT);
    }

    @Override
    public void saveDisclosureIndependent(StockDisclosure disclosure) {
        this.transactionTemplate.executeSingleWriteVoidIndependent(
                _ -> this.disclosureDao.saveDisclosure(disclosure));
    }


    @Override
    public @Nullable LocalDate queryLatestAnnouncementDate(long stockId) {
        return this.transactionTemplate.executeSingle(true,
                _ -> this.disclosureDao.queryLatestAnnouncementDate(stockId));
    }

    @Override
    public @Nullable LocalDate queryStartDateForSync(long stockId, LocalDate endDate) {
        return this.transactionTemplate.executeSingle(true,
                _ -> this.disclosureDao.queryStartDateForSync(stockId, endDate));
    }

    @Override
    public boolean isCompleted(long stockId, String url, LocalDate announcementDate) {
        return this.transactionTemplate.executeSingleNonNull(true,
                _ -> this.disclosureDao.isCompleted(stockId, url, announcementDate));
    }

    @Override
    protected StockDisclosureDao getDao() {
        return this.disclosureDao;
    }


    /// @see StockDisclosureServiceImpl#syncDisclosures
    private void syncOneStock(Stock stock, final LocalDate today) {

        if (this.disclosurePullLogService.notNeedPull(stock.id, today)) {
            return;
        }

        final LocalDate startDate;
        startDate = queryStartDateForSync(stock.id, today);
        if (startDate == null) {
            this.disclosurePullLogService.savePullLogIfNeed(stock.id, today);
            return;
        }

        final List<AkDisclosureReportInfo> rows;
        try {
            LOG.debug("调用 AKTOOL 获取 {} {} 公告 ...", stock.exchange, stock.code);
            rows = this.akToolsClient.disclosureReports(stock.exchange, stock.code,
                    MARKET, "", "", startDate, today);

            LOG.debug("调用 AKTOOL 获取 {} {} 公告 完成", stock.exchange, stock.code);
        } catch (RuntimeException e) {
            LOG.warn("disclosure sync failed for {}: {}", stock.code, e.getMessage(), e);
            return;
        }

        AkDisclosureReportInfo currentRow = null;
        try {
            final List<StockDisclosureDownloadRecord> recordList;
            recordList = toDownloadRecordList(stock, rows);
            this.downloadRecordService.batchSaveWithOnConflictDoNothingIndependent(recordList);

            StockDisclosure disclosure;
            DisclosureFileStore.StoredFile stored;

            final int rowCount = rows.size();
            AkDisclosureReportInfo row;
            StockDisclosureDownloadRecord record;

            for (int i = 0; i < rowCount; i++) {
                row = rows.get(i);
                currentRow = row;
                if (row.title == null || row.announcementDate == null || row.url == null) {
                    continue;
                }

                if (isCompleted(stock.id, row.url, row.announcementDate)) {
                    continue;
                }


                stored = this.disclosureFileStore.store(row);
                if (stored.fileHash() == null) {
                    continue;
                }

                record = recordList.get(i);
                record.fileHash = stored.fileHash();
                record.objectPath = stored.objectName();

                updateDownloadRecord(record);

                disclosure = toDomain(stock, row, stored);
                saveDisclosureIndependent(disclosure);

            } // loop

            this.disclosurePullLogService.savePullLogIfNeed(stock.id, today);
        } catch (Exception e) {
            final LocalDate announcementDate;
            announcementDate = currentRow == null ? null : currentRow.announcementDate;
            LOG.warn("disclosure sync failed for {} {} {} : {}", stock.exchange, stock.code,
                    announcementDate, e.getMessage(), e);
        }


    }


    /// @see #syncOneStock(Stock, LocalDate)
    private void updateDownloadRecord(StockDisclosureDownloadRecord record) {
        try {
            this.downloadRecordService.updateDownStatusIndependent(record);
        } catch (Exception e) {
            LOG.warn(e.getMessage(), e);
        }
    }

    /// @see StockDisclosureServiceImpl#syncOneStock
    private static StockDisclosure toDomain(Stock stock, AkDisclosureReportInfo info,
                                            DisclosureFileStore.StoredFile stored) {
        final StockDisclosure disclosure;
        disclosure = new StockDisclosure();

        disclosure.source = info.source;
        disclosure.fileHash = Objects.requireNonNull(stored.fileHash());
        disclosure.stockId = stock.id;

        disclosure.title = info.title;
        disclosure.announcementDate = info.announcementDate;
        disclosure.url = info.url;
        disclosure.objectPath = stored.objectName();

        return disclosure;
    }

    /// 将公告元数据转换为下载记录，下载前 fileHash 和 objectPath 为空。
    ///
    /// @see StockDisclosureServiceImpl#syncOneStock
    private static List<StockDisclosureDownloadRecord> toDownloadRecordList(
            Stock stock, List<AkDisclosureReportInfo> rows) {
        final List<StockDisclosureDownloadRecord> records;
        records = new ArrayList<>(rows.size());

        for (AkDisclosureReportInfo row : rows) {
            if (row.title == null || row.announcementDate == null || row.url == null) {
                continue;
            }

            final StockDisclosureDownloadRecord record;
            record = new StockDisclosureDownloadRecord();
            record.source = row.source;
            record.fileHash = null;
            record.stockId = stock.id;

            record.title = row.title;
            record.announcementDate = row.announcementDate;
            record.url = row.url;
            record.objectPath = null;

            records.add(record);
        } // loop

        return records;
    }

}
