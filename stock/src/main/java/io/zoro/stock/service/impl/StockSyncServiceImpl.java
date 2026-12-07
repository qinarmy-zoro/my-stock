package io.zoro.stock.service.impl;

import io.army.spring.sync.TransactionTemplate;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.zoro.stock.dao.*;
import io.zoro.stock.domain.*;
import io.zoro.stock.service.StockSyncService;
import io.zoro.stock.service.SyncPipelineService;
import io.zoro.stock.service.SyncSummary;
import io.zoro.stock.support.*;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/// Orchestrates **A-share data extraction** from AKTools into PostgreSQL and MinIO.
///
/// ### Phases
/// 1. `STOCK_LIST` — fetch the whole market list and upsert `stock`
/// 2. `BOARD` — build boards from code prefixes and backfill `stock.board_id`
/// 3. `COMPANY` — company profile + industry (`stock_company`, `stock_industry`)
/// 4. `IPO` — IPO issue price into `stock.issue_price`
/// 5. `CANDLE` — incremental qfq daily candles
/// 6. `BUSINESS` — main business + business segments
/// 7. `CAPITAL` — capital parties and holdings
/// 8. `ANNOUNCEMENT` — announcement metadata
/// 9. PDF transfer — download pending PDFs and upload to MinIO
///
/// ### Idempotency
/// Each phase loads existing unique keys before inserting, so re-running never duplicates rows.
/// Per-stock failures are isolated and appended to the run summary.
@Service("stockSyncService")
public class StockSyncServiceImpl extends ArmyBaseService implements StockSyncService, SyncPipelineService {

    private static final Logger LOG = LoggerFactory.getLogger(StockSyncServiceImpl.class);

    private static final String ALL = "ALL";

    private static final DateTimeFormatter DAY_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    /// Extract the announcement id from a CNINFO detail url.
    private static final Pattern ANNOUNCEMENT_ID_PATTERN = Pattern.compile("announcementId=(\\d+)");

    /// Extract the announcement date (`yyyy-MM-dd`) from a CNINFO detail url.
    private static final Pattern ANNOUNCEMENT_DATE_PATTERN = Pattern.compile("announcementTime=(\\d{4}-\\d{2}-\\d{2})");

    /// Candle insert chunk size; 14 columns per row keeps the bind count far below 65,535.
    private static final int CANDLE_BATCH_SIZE = 2000;

    /// Percentage factor for derived candle fields (amplitude / change pct).
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    /// Stocks per concurrent chunk; a crash loses at most this many stocks of progress.
    private static final int STOCK_CHUNK_SIZE = 10;

    /// Maximum PDF transfer attempts before a failed announcement stops being retried.
    private static final int MAX_PDF_RETRY = 3;

    /// PDF transfer batch size used by the automatic repair pass.
    private static final int PDF_REPAIR_BATCH_SIZE = 200;

    private final StockDao stockDao;

    private final StockBoardDao boardDao;

    private final StockIndustryDao industryDao;

    private final StockCandleDao candleDao;

    private final StockCompanyDao companyDao;

    private final StockBusinessDao businessDao;

    private final StockBusinessSegmentDao segmentDao;

    private final StockCapitalPartyDao partyDao;

    private final StockCapitalHoldingDao holdingDao;

    private final StockAnnouncementDao announcementDao;

    private final StockSyncCheckpointDao checkpointDao;

    private final AkToolsClient akToolsClient;

    private final MinioClient minioClient;

    private final StockSyncProperties properties;

    private final AkToolsProperties akToolsProperties;

    private final HttpClient downloadClient;

    private final ExecutorService stockPool;

    private final ExecutorService fullSyncExecutor;

    private final AtomicReference<SyncSummary> lastSummary = new AtomicReference<>(new SyncSummary());

    public StockSyncServiceImpl(TransactionTemplate transactionTemplate, StockDao stockDao,
                                StockBoardDao boardDao, StockIndustryDao industryDao,
                                StockCandleDao candleDao, StockCompanyDao companyDao,
                                StockBusinessDao businessDao, StockBusinessSegmentDao segmentDao,
                                StockCapitalPartyDao partyDao, StockCapitalHoldingDao holdingDao,
                                StockAnnouncementDao announcementDao, StockSyncCheckpointDao checkpointDao,
                                AkToolsClient akToolsClient, MinioClient minioClient,
                                StockSyncProperties properties, AkToolsProperties akToolsProperties) {
        super(transactionTemplate);
        this.stockDao = stockDao;
        this.boardDao = boardDao;
        this.industryDao = industryDao;
        this.candleDao = candleDao;
        this.companyDao = companyDao;
        this.businessDao = businessDao;
        this.segmentDao = segmentDao;
        this.partyDao = partyDao;
        this.holdingDao = holdingDao;
        this.announcementDao = announcementDao;
        this.checkpointDao = checkpointDao;
        this.akToolsClient = akToolsClient;
        this.minioClient = minioClient;
        this.properties = properties;
        this.akToolsProperties = akToolsProperties;
        final int concurrency = Math.max(1, Math.min(8, akToolsProperties.concurrency));
        this.stockPool = Executors.newFixedThreadPool(concurrency);
        this.fullSyncExecutor = Executors.newSingleThreadExecutor(r -> {
            final Thread thread = new Thread(r, "stock-full-sync");
            thread.setDaemon(true);
            return thread;
        });
        this.downloadClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
    }

    @Override
    public StockDao getDao() {
        return this.stockDao;
    }

    @PreDestroy
    public void shutdown() {
        this.stockPool.shutdownNow();
        this.fullSyncExecutor.shutdownNow();
    }

    /*################################## public api ##################################*/

    @Override
    public String startFullSync() {
        final String taskId = UUID.randomUUID().toString();
        this.fullSyncExecutor.submit(() -> runFullSync(taskId));
        return taskId;
    }

    @Override
    public String startAnnouncementRepair(int days) {
        final String taskId = UUID.randomUUID().toString();
        this.fullSyncExecutor.submit(() -> runAnnouncementRepair(taskId, days));
        return taskId;
    }

    /// Announcement-only line: no company / candle / business / capital phases, so the whole
    /// market finishes in the time of one announcement query per stock. PDFs are **not**
    /// transferred here; they are drained separately through the PDF endpoint.
    private void runAnnouncementRepair(String taskId, int days) {
        final SyncSummary summary;
        summary = newSummary("ANNOUNCEMENT_REPAIR");
        summary.taskId = taskId;
        summary.running = true;
        summary.startedTime = LocalDateTime.now();
        this.lastSummary.set(summary);
        try {
            final PhaseResult result;
            result = fetchRecentAnnouncements(days);
            summary.total = result.total + result.skipped;
            summary.failed = result.failed;
            summary.succeeded = summary.total - summary.failed;
            summary.message = "done";
            LOG.info("announcement repair finished, total={} succeeded={} failed={}",
                    summary.total, summary.succeeded, summary.failed);
        } catch (Exception e) {
            summary.message = e.getMessage();
            LOG.error("announcement repair failed", e);
        } finally {
            summary.running = false;
            summary.finishedTime = LocalDateTime.now();
            this.lastSummary.set(summary);
        }
    }

    @Override
    public SyncSummary syncOneStock(String code) {
        final SyncSummary summary = newSummary("SINGLE");
        summary.running = true;
        summary.startedTime = LocalDateTime.now();
        try {
            final Stock stock = ensureStock(code);
            final List<Stock> stocks = List.of(stock);
            summary.total = 1;
            syncCompanyPhase(stocks, summary);
            syncIpoPhase(stocks, summary);
            syncCandlePhase(stocks, summary);
            syncBusinessPhase(stocks, summary);
            syncCapitalPhase(stocks, summary);
            syncAnnouncementPhase(stocks, summary);
            downloadPdfs(50);
            summary.succeeded = 1;
        } catch (Exception e) {
            summary.failed = 1;
            summary.failedCodes.add(code);
            summary.message = e.getMessage();
            LOG.error("single stock sync failed: {}", code, e);
        } finally {
            summary.running = false;
            summary.finishedTime = LocalDateTime.now();
            lastSummary.set(summary);
        }
        return summary;
    }

    @Override
    public SyncSummary lastSummary() {
        return this.lastSummary.get();
    }

    @Override
    public List<StockSyncCheckpoint> queryCheckpoints() {
        return this.transactionTemplate.executeSingleNoNull(true,
                _ -> this.checkpointDao.findAll(StockSyncCheckpoint.class));
    }

    /*################################## pipeline (startup three-step) ##################################*/

    @Override
    public boolean isRunning() {
        return this.lastSummary.get().running;
    }

    @Override
    public List<Stock> allStocks() {
        return this.transactionTemplate.executeSingleNoNull(true,
                _ -> this.stockDao.findAllWithIdSort(Stock.class, true));
    }

    @Override
    public void syncMarketListAndBoard(SyncSummary summary) {
        syncStockList(summary);
        syncBoardPhase(summary);
    }

    @Override
    public void runPerStockPhases(List<Stock> stocks, SyncSummary summary) {
        syncCompanyPhase(stocks, summary);
        syncIpoPhase(stocks, summary);
        syncCandlePhase(stocks, summary);
        syncBusinessPhase(stocks, summary);
        syncCapitalPhase(stocks, summary);
        syncAnnouncementPhase(stocks, summary);
    }

    @Override
    public void runCompanyPhase(List<Stock> stocks, SyncSummary summary) {
        syncCompanyPhase(stocks, summary);
    }

    @Override
    public void runIpoPhase(List<Stock> stocks, SyncSummary summary) {
        syncIpoPhase(stocks, summary);
    }

    @Override
    public void runCandlePhase(List<Stock> stocks, SyncSummary summary) {
        syncCandlePhase(stocks, summary);
    }

    @Override
    public void runBusinessPhase(List<Stock> stocks, SyncSummary summary) {
        syncBusinessPhase(stocks, summary);
    }

    @Override
    public void downloadPendingPdfs(int batchSize) {
        downloadPdfs(batchSize);
    }

    @Override
    public void publishSummary(SyncSummary summary) {
        this.lastSummary.set(summary);
    }

    @Override
    public void submitSyncTask(Runnable task) {
        this.fullSyncExecutor.submit(task);
    }

    /*################################## full sync ##################################*/

    private void runFullSync(String taskId) {
        final SyncSummary summary = newSummary("FULL");
        summary.taskId = taskId;
        summary.running = true;
        summary.startedTime = LocalDateTime.now();
        this.lastSummary.set(summary);
        try {
            syncStockList(summary);
            syncBoardPhase(summary);

            final List<Stock> stocks = this.transactionTemplate.executeSingleNoNull(true,
                    _ -> this.stockDao.findAllWithIdSort(Stock.class, true));
            summary.total = stocks.size();
            LOG.info("full sync started, {} stocks", stocks.size());

            syncCompanyPhase(stocks, summary);
            syncIpoPhase(stocks, summary);
            syncCandlePhase(stocks, summary);
            syncBusinessPhase(stocks, summary);
            syncCapitalPhase(stocks, summary);
            syncAnnouncementPhase(stocks, summary);
            if (this.properties.sync.downloadPdf) {
                downloadPdfs(200);
            }
            collectTableCounts(summary);
            summary.succeeded = summary.total - summary.failed;
            summary.message = "done";
        } catch (Exception e) {
            summary.message = e.getMessage();
            LOG.error("full sync failed", e);
        } finally {
            summary.running = false;
            summary.finishedTime = LocalDateTime.now();
            this.lastSummary.set(summary);
        }
    }

    private SyncSummary newSummary(String mode) {
        final SyncSummary summary = new SyncSummary();
        summary.taskId = UUID.randomUUID().toString();
        summary.mode = mode;
        return summary;
    }

    private void collectTableCounts(SyncSummary summary) {
        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, true, _ -> {
            summary.tableCounts.put("stock", this.stockDao.rowCount(Stock.class));
            summary.tableCounts.put("stock_board", this.boardDao.rowCount(StockBoard.class));
            summary.tableCounts.put("stock_industry", this.industryDao.rowCount(StockIndustry.class));
            summary.tableCounts.put("stock_candle", this.candleDao.rowCount(StockCandle.class));
            summary.tableCounts.put("stock_company", this.companyDao.rowCount(StockCompany.class));
            summary.tableCounts.put("stock_business", this.businessDao.rowCount(StockBusiness.class));
            summary.tableCounts.put("stock_business_segment", this.segmentDao.rowCount(StockBusinessSegment.class));
            summary.tableCounts.put("stock_capital_party", this.partyDao.rowCount(StockCapitalParty.class));
            summary.tableCounts.put("stock_capital_holding", this.holdingDao.rowCount(StockCapitalHolding.class));
            summary.tableCounts.put("stock_announcement", this.announcementDao.rowCount(StockAnnouncement.class));
        });
    }

    /*################################## phase: stock list ##################################*/

    private void syncStockList(SyncSummary summary) {
        final TaskHandle task = beginTask(SyncTaskType.STOCK_LIST);
        PhaseResult result = new PhaseResult();
        try {
            final List<Map<String, Object>> rows = this.akToolsClient.stockList();
            final Map<String, Stock> existing = new HashMap<>();
            for (Stock stock : this.transactionTemplate.executeSingleNoNull(true,
                    _ -> this.stockDao.findAllWithIdSort(Stock.class, true))) {
                existing.put(key(stock.exchange, stock.code), stock);
            }

            final List<Stock> toInsert = new ArrayList<>();
            for (Map<String, Object> row : rows) {
                final String code = AkToolsRowReader.str(row, "code", "股票代码", "证券代码", "代码");
                final String name = AkToolsRowReader.str(row, "name", "股票简称", "证券简称", "名称");
                if (code == null || name == null || code.length() < 5) {
                    continue;
                }
                final Exchange exchange = SyncConstants.exchangeOf(code);
                final Stock old = existing.get(key(exchange, code));
                if (old == null) {
                    final Stock stock = new Stock();
                    stock.exchange = exchange;
                    stock.code = code;
                    stock.name = name;
                    stock.status = name.contains("ST") ? StockStatus.STOPT : StockStatus.NORMAL;
                    toInsert.add(stock);
                } else if (!name.equals(old.name)) {
                    this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                            _ -> this.stockDao.updateField(Stock.class, old.id, "name", name));
                    result.done++;
                }
            }
            if (!toInsert.isEmpty()) {
                this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                        _ -> this.stockDao.batchSave(toInsert));
            }
            result.done += toInsert.size();
            result.total = rows.size();
        } catch (Exception e) {
            result.failed++;
            result.failedCodes.add("STOCK_LIST");
            LOG.error("stock list phase failed", e);
        }
        finishTask(task, result, summary);
        summary.tableCounts.put(SyncTaskType.STOCK_LIST.name(), result.done);
    }

    /*################################## phase: board ##################################*/

    private void syncBoardPhase(SyncSummary summary) {
        final TaskHandle task = beginTask(SyncTaskType.BOARD);
        final PhaseResult result = new PhaseResult();
        try {
            final Map<String, StockBoard> boards = new HashMap<>();
            for (StockBoard board : this.transactionTemplate.executeSingleNoNull(true,
                    _ -> this.boardDao.findAll(StockBoard.class))) {
                boards.put(key(board.exchange, board.code), board);
            }

            final List<Stock> stocks = this.transactionTemplate.executeSingleNoNull(true,
                    _ -> this.stockDao.findAllWithIdSort(Stock.class, true));
            for (Stock stock : stocks) {
                final String boardCode = SyncConstants.boardCodeOf(stock.code);
                final String boardKey = key(stock.exchange, boardCode);
                StockBoard board = boards.get(boardKey);
                if (board == null) {
                    final StockBoard created = new StockBoard();
                    created.exchange = stock.exchange;
                    created.code = boardCode;
                    created.name = SyncConstants.boardNameOf(boardCode);
                    created.source = "DERIVED";
                    this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                            _ -> this.boardDao.save(created));
                    boards.put(boardKey, created);
                    board = created;
                }
                if (stock.boardId == null || stock.boardId != board.id) {
                    final long boardId = board.id;
                    this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                            _ -> this.stockDao.updateField(Stock.class, stock.id, "boardId", boardId));
                }
                result.done++;
            }
            result.total = stocks.size();
        } catch (Exception e) {
            result.failed++;
            result.failedCodes.add("BOARD");
            LOG.error("board phase failed", e);
        }
        finishTask(task, result, summary);
        summary.tableCounts.put(SyncTaskType.BOARD.name(), result.done);
    }

    /*################################## phase: company + industry ##################################*/

    private void syncCompanyPhase(List<Stock> stocks, SyncSummary summary) {
        final TaskHandle task = beginTask(SyncTaskType.COMPANY);
        final Map<String, Long> industryIds = new ConcurrentHashMap<>();
        for (StockIndustry industry : this.transactionTemplate.executeSingleNoNull(true,
                _ -> this.industryDao.findAll(StockIndustry.class))) {
            industryIds.put(industry.name, industry.id);
        }
        final AtomicLong industryCount = new AtomicLong();

        final PhaseResult result = forEachStock(task, stocks, stock -> {
            // Incremental: a stock whose profile is already stored must not be requested again.
            final StockCompany stored = this.transactionTemplate.executeSingle(true,
                    _ -> this.companyDao.findCompany(stock.id));
            if (stored != null) {
                return;
            }
            final List<Map<String, Object>> rows = this.akToolsClient.companyProfile(stock.code);
            if (rows.isEmpty()) {
                return;
            }
            final Map<String, Object> row = rows.getFirst();
            final String industryName = AkToolsRowReader.str(row, "所属行业", "行业", "所属行业板块");
            final StockCompany company = new StockCompany();
            company.stockId = stock.id;
            company.fullName = AkToolsRowReader.str(row, "公司名称", "公司全称");
            company.englishName = AkToolsRowReader.str(row, "英文名称");
            company.usedName = AkToolsRowReader.str(row, "曾用简称", "曾用名");
            company.legalRepresentative = AkToolsRowReader.str(row, "法人代表", "法定代表人");
            company.registeredCapital = AkToolsRowReader.str(row, "注册资金", "注册资本");
            company.establishmentDate = AkToolsRowReader.date(row, "成立日期");
            company.listingDate = AkToolsRowReader.date(row, "上市日期");
            company.website = AkToolsRowReader.str(row, "官方网站", "公司网址");
            company.email = AkToolsRowReader.str(row, "电子邮箱", "邮箱");
            company.phone = AkToolsRowReader.str(row, "联系电话", "电话");
            company.fax = AkToolsRowReader.str(row, "传真");
            company.registeredAddress = AkToolsRowReader.str(row, "注册地址");
            company.officeAddress = AkToolsRowReader.str(row, "办公地址");
            company.postalCode = AkToolsRowReader.str(row, "邮政编码");
            company.mainBusiness = AkToolsRowReader.str(row, "主营业务");
            company.businessScope = AkToolsRowReader.str(row, "经营范围");
            company.companyIntro = AkToolsRowReader.str(row, "机构简介", "公司简介");
            company.source = "CNINFO";

            final Long industryId;
            if (industryName == null) {
                industryId = null;
            } else {
                industryId = ensureIndustry(industryName, industryIds);
            }
            if (industryId != null) {
                industryCount.incrementAndGet();
            }

            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
                this.companyDao.save(company);
                if (company.fullName != null) {
                    this.stockDao.updateField(Stock.class, stock.id, "fullName", company.fullName);
                }
                if (industryId != null && !industryId.equals(stock.industryId)) {
                    this.stockDao.updateField(Stock.class, stock.id, "industryId", industryId);
                }
                if (company.listingDate != null) {
                    this.stockDao.updateField(Stock.class, stock.id, "listingDate", company.listingDate);
                }
            });
        });
        finishTask(task, result, summary);
        summary.tableCounts.put(SyncTaskType.COMPANY.name(), result.done);
        summary.tableCounts.put(SyncTaskType.INDUSTRY.name(), industryCount.get());
        finishTask(beginTask(SyncTaskType.INDUSTRY), new PhaseResult(), summary);
    }

    private Long ensureIndustry(String name, Map<String, Long> industryIds) {
        Long id = industryIds.get(name);
        if (id != null) {
            return id;
        }
        synchronized (industryIds) {
            id = industryIds.get(name);
            if (id != null) {
                return id;
            }
            final StockIndustry industry = new StockIndustry();
            industry.name = name;
            industry.source = "CNINFO";
            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                    _ -> this.industryDao.save(industry));
            industryIds.put(name, industry.id);
            return industry.id;
        }
    }

    /*################################## phase: ipo ##################################*/

    private void syncIpoPhase(List<Stock> stocks, SyncSummary summary) {
        final PhaseResult result = forEachStock(stocks, stock -> {
            // Incremental: a stock whose issue price is already stored must not be requested again.
            if (stock.issuePrice != null) {
                return;
            }
            final List<Map<String, Object>> rows = this.akToolsClient.stockIpoInfo(stock.code);
            Map<String, Object> priceRow = null;
            for (Map<String, Object> row : rows) {
                final String item = AkToolsRowReader.str(row, "item", "项目");
                if (item != null && item.startsWith("发行价")) {
                    priceRow = row;
                    break;
                }
            }
            final BigDecimal issuePrice;
            issuePrice = priceRow == null ? null : AkToolsRowReader.decimal(priceRow, "value", "值");
            if (issuePrice == null) {
                return;
            }
            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                    _ -> this.stockDao.updateField(Stock.class, stock.id, "issuePrice", issuePrice));
        });
        summary.tableCounts.put("IPO", result.done);
    }

    /*################################## phase: candle ##################################*/

    private void syncCandlePhase(List<Stock> stocks, SyncSummary summary) {
        final TaskHandle task = beginTask(SyncTaskType.CANDLE);
        final LocalDate today = LocalDate.now();
        final PhaseResult result = forEachStock(task, stocks, stock -> {
            final LocalDate max = this.transactionTemplate.executeSingle(true,
                    _ -> this.candleDao.maxCandleDate(stock.id));
            LocalDate start = max == null ? this.properties.sync.candleStartDate : max.plusDays(1);
            if (start.isAfter(today)) {
                return;
            }
            final BigDecimal lastClose;
            if (max == null) {
                lastClose = null;
            } else {
                lastClose = this.transactionTemplate.executeSingle(true,
                        _ -> this.candleDao.lastCandleClose(stock.id));
            }
            final List<Map<String, Object>> rows = this.akToolsClient.dailyCandle(stock.code, start, today);
            if (rows.isEmpty()) {
                return;
            }
            final List<StockCandle> candles = new ArrayList<>(rows.size());
            for (Map<String, Object> row : rows) {
                final LocalDate tradeDate = AkToolsRowReader.date(row, "日期", "交易日期", "date");
                if (tradeDate == null) {
                    continue;
                }
                final StockCandle candle = new StockCandle();
                candle.stockId = stock.id;
                candle.tradeDate = tradeDate;
                candle.adjustType = AdjustType.QFQ;
                candle.open = AkToolsRowReader.decimal(row, "开盘", "开盘价", "open");
                candle.high = AkToolsRowReader.decimal(row, "最高", "最高价", "high");
                candle.low = AkToolsRowReader.decimal(row, "最低", "最低价", "low");
                candle.close = AkToolsRowReader.decimal(row, "收盘", "收盘价", "close");
                candle.prevClose = AkToolsRowReader.decimal(row, "昨收", "昨日收盘");
                candle.volume = AkToolsRowReader.decimal(row, "成交量", "volume");
                candle.amount = AkToolsRowReader.decimal(row, "成交额", "amount");
                candle.amplitude = AkToolsRowReader.decimal(row, "振幅");
                candle.chgPct = AkToolsRowReader.decimal(row, "涨跌幅");
                candle.changeAmount = AkToolsRowReader.decimal(row, "涨跌额");
                candle.turnoverRate = normalizeTurnover(row);
                candles.add(candle);
            }
            if (!candles.isEmpty()) {
                candles.sort(Comparator.comparing(candle -> candle.tradeDate));
                fillDerivedFields(candles, lastClose);
                // PostgreSQL caps a statement at 65,535 bind parameters; chunk to stay below it.
                this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
                    for (int from = 0; from < candles.size(); from += CANDLE_BATCH_SIZE) {
                        this.candleDao.batchSave(candles.subList(from, Math.min(from + CANDLE_BATCH_SIZE, candles.size())));
                    }
                });
            }
        });
        finishTask(task, result, summary);
        summary.tableCounts.put(SyncTaskType.CANDLE.name(), result.done);
    }

    /// Tencent K-line rows carry no prev-close/change columns; derive them from the previous close.
    private static void fillDerivedFields(List<StockCandle> candles, BigDecimal baseClose) {
        BigDecimal previous = baseClose;
        for (StockCandle candle : candles) {
            if (candle.prevClose == null && previous != null) {
                candle.prevClose = previous;
                if (candle.close != null) {
                    candle.changeAmount = candle.close.subtract(previous);
                    if (previous.signum() != 0) {
                        candle.chgPct = candle.changeAmount.multiply(HUNDRED)
                                .divide(previous, 3, RoundingMode.HALF_UP);
                        if (candle.high != null && candle.low != null) {
                            candle.amplitude = candle.high.subtract(candle.low).multiply(HUNDRED)
                                    .divide(previous, 3, RoundingMode.HALF_UP);
                        }
                    }
                }
            }
            if (candle.close != null) {
                previous = candle.close;
            }
        }
    }

    /// Normalize turnover into a **percentage** regardless of the provider's representation.
    ///
    /// <p>Tencent `stock_zh_a_hist_tx` reports `turnover` as a ratio (0.0037 = 0.37 %), while
    /// Eastmoney's `换手率` column already carries a percentage. Scale only the ratio form
    /// (detected by the presence of the `turnover` key and absence of `换手率`) so the stored
    /// `turnover_rate` is always a percentage.</p>
    private static BigDecimal normalizeTurnover(Map<String, Object> row) {
        final BigDecimal value;
        value = AkToolsRowReader.decimal(row, "换手率", "turnover");
        final BigDecimal result;
        if (value == null) {
            result = null;
        } else {
            final boolean ratio = row.containsKey("turnover") && !row.containsKey("换手率");
            result = ratio ? value.multiply(HUNDRED) : value;
        }
        return result;
    }

    /*################################## phase: business ##################################*/

    private void syncBusinessPhase(List<Stock> stocks, SyncSummary summary) {
        final TaskHandle task = beginTask(SyncTaskType.BUSINESS);
        final PhaseResult result = forEachStock(task, stocks, stock -> {
            // Incremental: skip stocks whose business intro or segments are already stored.
            final boolean stored = this.transactionTemplate.executeNoNull(Isolation.READ_COMMITTED, true,
                    _ -> this.businessDao.findBusiness(stock.id) != null || !this.segmentDao.querySegmentKeys(stock.id).isEmpty());
            if (stored) {
                return;
            }
            final List<Map<String, Object>> introRows = this.akToolsClient.mainBusiness(stock.code);
            final List<Map<String, Object>> segmentRows = this.akToolsClient.businessSegment(stock.code);

            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
                if (!introRows.isEmpty()) {
                    final Map<String, Object> row = introRows.get(0);
                    final StockBusiness business = new StockBusiness();
                    business.stockId = stock.id;
                    business.mainBusiness = AkToolsRowReader.str(row, "主营业务", "主营介绍");
                    business.productType = AkToolsRowReader.str(row, "产品类型");
                    business.productName = AkToolsRowReader.str(row, "产品名称");
                    business.businessScope = AkToolsRowReader.str(row, "经营范围");
                    business.source = "THS";
                    this.businessDao.save(business);
                }

                if (!segmentRows.isEmpty()) {
                    final Set<String> keys = this.segmentDao.querySegmentKeys(stock.id);
                    final List<StockBusinessSegment> toSave = new ArrayList<>();
                    for (Map<String, Object> row : segmentRows) {
                        final LocalDate reportDate = AkToolsRowReader.date(row, "报告日期", "报告期");
                        final String segmentName = AkToolsRowReader.str(row, "主营构成", "构成", "分项");
                        if (reportDate == null || segmentName == null) {
                            continue;
                        }
                        // `stock_zygc_em` carries the category in `分类类型` (e.g. 按地区分类);
                        // `分类` / `分类方式` are older column names kept as fallbacks.
                        final String category = AkToolsRowReader.str(row, "分类类型", "分类", "分类方式");
                        final SegmentType type = category != null
                                && (category.contains("地区") || category.contains("区域"))
                                ? SegmentType.REGION : SegmentType.PRODUCT;
                        final String segmentKey = StockBusinessSegmentDao.segmentKey(reportDate, type, segmentName);
                        if (keys.contains(segmentKey)) {
                            continue;
                        }
                        final StockBusinessSegment segment = new StockBusinessSegment();
                        segment.stockId = stock.id;
                        segment.reportDate = reportDate;
                        segment.segmentType = type;
                        segment.segmentName = segmentName;
                        segment.revenue = AkToolsRowReader.decimal(row, "主营收入", "营业收入");
                        segment.revenueRatio = AkToolsRowReader.decimal(row, "收入比例");
                        segment.cost = AkToolsRowReader.decimal(row, "主营成本", "营业成本");
                        segment.costRatio = AkToolsRowReader.decimal(row, "成本比例");
                        segment.profit = AkToolsRowReader.decimal(row, "主营利润");
                        segment.profitRatio = AkToolsRowReader.decimal(row, "利润比例");
                        segment.grossMargin = AkToolsRowReader.decimal(row, "毛利率");
                        segment.source = "EM";
                        toSave.add(segment);
                        keys.add(segmentKey);
                    }
                    if (!toSave.isEmpty()) {
                        this.segmentDao.batchSave(toSave);
                    }
                }
            });
        });
        finishTask(task, result, summary);
        summary.tableCounts.put(SyncTaskType.BUSINESS.name(), result.done);
    }

    /*################################## phase: capital ##################################*/

    private void syncCapitalPhase(List<Stock> stocks, SyncSummary summary) {
        final TaskHandle task = beginTask(SyncTaskType.CAPITAL);
        final Map<String, Long> partyIds = new ConcurrentHashMap<>();
        for (StockCapitalParty party : this.transactionTemplate.executeSingleNoNull(true,
                _ -> this.partyDao.findAll(StockCapitalParty.class))) {
            partyIds.put(party.name, party.id);
        }
        final Map<String, Stock> stocksByName = new HashMap<>();
        for (Stock stock : stocks) {
            stocksByName.put(stock.name, stock);
        }
        final Map<String, List<Map<String, Object>>> controlRowsByCode = loadControlRows();

        final PhaseResult result = forEachStock(task, stocks, stock -> {
            // Incremental: skip stocks that already have holder rows.
            final Set<String> storedKeys = this.transactionTemplate.executeSingleNoNull(true,
                    _ -> this.holdingDao.queryHoldingKeys(stock.id));
            if (!storedKeys.isEmpty()) {
                return;
            }
            final List<Map<String, Object>> mainRows = safeMainHolders(stock.code);
            final List<Map<String, Object>> controlRows = controlRowsByCode.getOrDefault(stock.code, List.of());
            if (mainRows.isEmpty() && controlRows.isEmpty()) {
                return;
            }

            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
                final Set<String> keys = this.holdingDao.queryHoldingKeys(stock.id);
                final List<StockCapitalHolding> toSave = new ArrayList<>();

                int rank = 0;
                for (Map<String, Object> row : mainRows) {
                    final String name = AkToolsRowReader.str(row, "股东名称", "持有人名称");
                    if (name == null) {
                        continue;
                    }
                    rank++;
                    final Long partyId = ensureParty(name, partyIds, stocksByName);
                    final LocalDate reportDate = defaultDate(AkToolsRowReader.date(row, "截至日期", "报告期", "报告日期"));
                    final String holdingKey = StockCapitalHoldingDao.holdingKey(partyId, HoldingType.TOP10, reportDate);
                    if (keys.contains(holdingKey)) {
                        continue;
                    }
                    final StockCapitalHolding holding = new StockCapitalHolding();
                    holding.stockId = stock.id;
                    holding.capitalPartyId = partyId;
                    holding.holdingType = HoldingType.TOP10;
                    holding.rankNo = rank;
                    holding.holdShares = AkToolsRowReader.decimal(row, "持股数量", "持股数");
                    holding.holdRatio = AkToolsRowReader.decimal(row, "持股比例");
                    holding.shareNature = AkToolsRowReader.str(row, "股本性质", "股份性质");
                    holding.reportDate = reportDate;
                    holding.source = "CNINFO";
                    toSave.add(holding);
                    keys.add(holdingKey);
                }

                for (Map<String, Object> row : controlRows) {
                    final String names = AkToolsRowReader.str(row, "实际控制人名称", "控股股东", "股东名称");
                    if (names == null) {
                        continue;
                    }
                    final LocalDate reportDate = defaultDate(AkToolsRowReader.date(row, "变动日期", "截至日期", "报告期"));
                    final BigDecimal shares = tenThousandShares(AkToolsRowReader.decimal(row, "控股数量", "持股数量"));
                    final BigDecimal ratio = AkToolsRowReader.decimal(row, "控股比例", "持股比例");
                    for (String name : splitParties(names)) {
                        final Long partyId = ensureParty(name, partyIds, stocksByName);
                        final String holdingKey = StockCapitalHoldingDao.holdingKey(partyId, HoldingType.CONTROLLER, reportDate);
                        if (keys.contains(holdingKey)) {
                            continue;
                        }
                        final StockCapitalHolding holding = new StockCapitalHolding();
                        holding.stockId = stock.id;
                        holding.capitalPartyId = partyId;
                        holding.holdingType = HoldingType.CONTROLLER;
                        holding.rankNo = 0;
                        holding.holdShares = shares;
                        holding.holdRatio = ratio;
                        holding.reportDate = reportDate;
                        holding.source = "CNINFO";
                        toSave.add(holding);
                        keys.add(holdingKey);
                    }
                }

                if (!toSave.isEmpty()) {
                    this.holdingDao.batchSave(toSave);
                }
            });
        });
        finishTask(task, result, summary);
        summary.tableCounts.put(SyncTaskType.CAPITAL.name(), result.done);
    }

    /// Load the market-wide controller statistics once and group rows by stock code.
    private Map<String, List<Map<String, Object>>> loadControlRows() {
        try {
            final Map<String, List<Map<String, Object>>> rowsByCode = new HashMap<>();
            for (Map<String, Object> row : this.akToolsClient.controlHolders("实际控制人")) {
                final String code = AkToolsRowReader.str(row, "证券代码", "股票代码");
                if (code != null) {
                    rowsByCode.computeIfAbsent(code, k -> new ArrayList<>()).add(row);
                }
            }
            return rowsByCode;
        } catch (RuntimeException e) {
            LOG.warn("control holder interface unavailable: {}", e.getMessage());
            return Map.of();
        }
    }

    /// A per-stock holder interface failure must not fail the whole capital phase.
    private List<Map<String, Object>> safeMainHolders(String code) {
        try {
            return this.akToolsClient.mainHolders(code);
        } catch (RuntimeException e) {
            LOG.warn("main holder interface failed for {}: {}", code, e.getMessage());
            return List.of();
        }
    }

    private static List<String> splitParties(String names) {
        final List<String> parties = new ArrayList<>(2);
        for (String name : names.split("[;；]")) {
            final String trimmed = name.trim();
            if (!trimmed.isEmpty()) {
                parties.add(trimmed);
            }
        }
        return parties;
    }

    /// Controller share counts are reported in ten-thousand shares; normalize to shares.
    private static BigDecimal tenThousandShares(BigDecimal shares) {
        return shares == null ? null : shares.multiply(BigDecimal.valueOf(10000L));
    }

    private Long ensureParty(String name, Map<String, Long> partyIds, Map<String, Stock> stocksByName) {
        Long id = partyIds.get(name);
        if (id != null) {
            return id;
        }
        synchronized (partyIds) {
            id = partyIds.get(name);
            if (id != null) {
                return id;
            }
            final StockCapitalParty party = new StockCapitalParty();
            party.name = name;
            party.source = "CNINFO";
            final Stock listed = stocksByName.get(name);
            if (listed != null) {
                party.partyType = PartyType.LISTED_STOCK;
                party.stockId = listed.id;
            } else {
                party.partyType = isInstitution(name) ? PartyType.INSTITUTION : PartyType.NATURAL_PERSON;
            }
            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                    _ -> this.partyDao.save(party));
            partyIds.put(name, party.id);
            return party.id;
        }
    }

    private static boolean isInstitution(String name) {
        return name.contains("公司") || name.contains("集团") || name.contains("基金")
                || name.contains("证券") || name.contains("银行") || name.contains("合伙")
                || name.contains("中心") || name.contains("协会") || name.contains("大学");
    }

    private static LocalDate defaultDate(LocalDate date) {
        return date == null ? LocalDate.of(1970, 1, 1) : date;
    }

    /*################################## phase: announcement ##################################*/

    private void syncAnnouncementPhase(List<Stock> stocks, SyncSummary summary) {
        final TaskHandle task = beginTask(SyncTaskType.ANNOUNCEMENT);
        final LocalDate today = LocalDate.now();
        final LocalDate globalStart = this.properties.sync.announcementStartDate;
        final PhaseResult result = forEachStock(task, stocks, stock -> {
            // Incremental: resume from the latest stored publish time minus a 7-day overlap.
            final LocalDateTime latest = this.transactionTemplate.executeSingle(true,
                    _ -> this.announcementDao.maxAnnouncementTime(stock.id));
            LocalDate start = globalStart;
            if (latest != null) {
                final LocalDate incremental = latest.toLocalDate().minusDays(7);
                if (incremental.isAfter(start)) {
                    start = incremental;
                }
            }
            final List<Map<String, Object>> rows = this.akToolsClient.announcements(stock.code, start, today);
            storeAnnouncements(stock, rows);
        });
        finishTask(task, result, summary);
        summary.tableCounts.put(SyncTaskType.ANNOUNCEMENT.name(), result.done);
    }

    /// Re-fetch the last `days` days of announcements for every stock, then retry failed PDFs.
    ///
    /// ### Idempotency
    /// Inserts are deduplicated by `announcement_key`, so re-running the repair stores nothing twice;
    /// PDF transfer picks up `PENDING` rows plus `FAILED` rows below `MAX_PDF_RETRY`.
    @Override
    public void repairRecentAnnouncements(int days) {
        final PhaseResult result;
        result = fetchRecentAnnouncements(days);
        downloadPdfs(PDF_REPAIR_BATCH_SIZE);
        LOG.info("[announcement] repair finished, succeeded={}, failed={}", result.done, result.failed);
    }

    /// Re-fetch the recent announcement window for every stock (metadata only).
    private PhaseResult fetchRecentAnnouncements(int days) {
        final int window = Math.max(1, days);
        final LocalDate end = LocalDate.now();
        final LocalDate start = end.minusDays(window - 1L);
        final List<Stock> stocks = allStocks();
        final PhaseResult result = forEachStock(stocks, stock -> {
            final List<Map<String, Object>> rows = this.akToolsClient.announcements(stock.code, start, end);
            storeAnnouncements(stock, rows);
        });
        LOG.info("[announcement] repaired {} -> {}, succeeded={}, failed={}", start, end, result.done, result.failed);
        return result;
    }

    /// Persist announcement rows for one stock; idempotent through `announcement_key`.
    private void storeAnnouncements(Stock stock, List<Map<String, Object>> rows) {
        if (rows.isEmpty()) {
            return;
        }
        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
            final Set<String> keys = this.announcementDao.queryAnnouncementKeys(stock.id);
            for (Map<String, Object> row : rows) {
                final String title = AkToolsRowReader.str(row, "公告标题", "标题");
                final LocalDateTime publishTime = AkToolsRowReader.dateTime(row, "公告时间", "发布日期", "公告日期");
                if (title == null || publishTime == null) {
                    continue;
                }
                final String announcementKey = sha256(stock.id + "|" + publishTime + "|" + title);
                if (keys.contains(announcementKey)) {
                    continue;
                }
                final String detailUrl = AkToolsRowReader.str(row, "公告链接", "公告网址", "链接", "pdf");
                final String pdfUrl = resolvePdfUrl(detailUrl);
                final StockAnnouncement announcement = new StockAnnouncement();
                announcement.stockId = stock.id;
                announcement.title = title;
                announcement.noticeType = AkToolsRowReader.str(row, "公告类型", "类别");
                announcement.publishTime = publishTime;
                announcement.announcementKey = announcementKey;
                announcement.source = "CNINFO";
                announcement.sourceUrl = detailUrl;
                announcement.pdfUrl = pdfUrl;
                announcement.bucket = this.properties.minio.bucket;
                if (pdfUrl == null) {
                    announcement.downloadStatus = AnnouncementStatus.FAILED;
                    announcement.failReason = "missing pdf url";
                } else {
                    announcement.downloadStatus = AnnouncementStatus.PENDING;
                }
                this.announcementDao.save(announcement);
                keys.add(announcementKey);
            }
        });
    }

    /*################################## PDF transfer ##################################*/

    private void downloadPdfs(int batchSize) {
        final long maxRounds = 2000L;
        int processed = 0;
        for (long round = 0; round < maxRounds; round++) {
            final List<StockAnnouncement> batch = this.transactionTemplate.executeSingleNoNull(true,
                    _ -> this.announcementDao.queryDownloadable(MAX_PDF_RETRY, batchSize));
            if (batch.isEmpty()) {
                break;
            }
            for (StockAnnouncement announcement : batch) {
                downloadOne(announcement);
            }
            processed += batch.size();
        }
        LOG.info("[announcement] pdf transfer finished, processed={}", processed);
    }

    private void downloadOne(StockAnnouncement announcement) {
        if (announcement.pdfUrl == null || announcement.pdfUrl.isBlank()) {
            markFailed(announcement, "missing pdf url");
            return;
        }
        try {
            final HttpRequest request = HttpRequest.newBuilder(URI.create(announcement.pdfUrl))
                    .timeout(Duration.ofMinutes(3))
                    .GET()
                    .build();
            final HttpResponse<byte[]> response = this.downloadClient.send(request,
                    HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() / 100 != 2) {
                markFailed(announcement, "http " + response.statusCode());
                return;
            }
            final byte[] bytes = response.body();
            if (bytes == null || bytes.length == 0) {
                markFailed(announcement, "empty pdf");
                return;
            }
            final String objectKey = announcementKeyToObjectKey(announcement);
            final String etag;
            try (ByteArrayInputStream in = new ByteArrayInputStream(bytes)) {
                etag = this.minioClient.putObject(PutObjectArgs.builder()
                        .bucket(announcement.bucket == null ? this.properties.minio.bucket : announcement.bucket)
                        .object(objectKey)
                        .stream(in, bytes.length, -1)
                        .contentType("application/pdf")
                        .build()).etag();
            }
            final String digest = sha256Hex(bytes);
            final long size = bytes.length;
            this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
                this.announcementDao.updateAnnouncementField(announcement.id, "objectKey", objectKey);
                this.announcementDao.updateAnnouncementField(announcement.id, "etag", etag);
                this.announcementDao.updateAnnouncementField(announcement.id, "fileSize", size);
                this.announcementDao.updateAnnouncementField(announcement.id, "sha256", digest);
                this.announcementDao.updateAnnouncementField(announcement.id, "downloadStatus", AnnouncementStatus.DONE);
            });
        } catch (Exception e) {
            final String reason;
            reason = e.getClass().getSimpleName() + ": " + e.getMessage();
            LOG.warn("download announcement {} failed: {}", announcement.id, reason);
            markFailed(announcement, reason);
        }
    }

    private void markFailed(StockAnnouncement announcement, String reason) {
        final String message;
        if (reason == null) {
            message = "unknown";
        } else if (reason.length() > 900) {
            message = reason.substring(0, 900);
        } else {
            message = reason;
        }
        final int retry = announcement.retryCount + 1;
        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
            this.announcementDao.updateAnnouncementField(announcement.id, "downloadStatus", AnnouncementStatus.FAILED);
            this.announcementDao.updateAnnouncementField(announcement.id, "failReason", message);
            this.announcementDao.updateAnnouncementField(announcement.id, "retryCount", retry);
        });
    }

    private String announcementKeyToObjectKey(StockAnnouncement announcement) {
        final String prefix = this.properties.minio.pdfPrefix;
        final String day = announcement.publishTime.format(DAY_FMT);
        return prefix + "/" + announcement.stockId + "/" + day + "/" + announcement.announcementKey + ".pdf";
    }

    /*################################## stock helpers ##################################*/

    private Stock ensureStock(String code) {
        final Exchange exchange = SyncConstants.exchangeOf(code);
        final Stock existing = this.transactionTemplate.executeSingle(true,
                _ -> this.stockDao.findStock(exchange, code));
        if (existing != null) {
            return existing;
        }
        final List<Map<String, Object>> rows = this.akToolsClient.stockList();
        String name = null;
        for (Map<String, Object> row : rows) {
            final String rowCode = AkToolsRowReader.str(row, "code", "股票代码", "证券代码", "代码");
            if (code.equals(rowCode)) {
                name = AkToolsRowReader.str(row, "name", "股票简称", "证券简称", "名称");
                break;
            }
        }
        if (name == null) {
            throw new IllegalArgumentException("stock not found in AKTools list: " + code);
        }
        final String stockName = name;
        final Stock stock = new Stock();
        stock.exchange = exchange;
        stock.code = code;
        stock.name = stockName;
        stock.status = stockName.contains("ST") ? StockStatus.STOPT : StockStatus.NORMAL;
        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false,
                _ -> this.stockDao.save(stock));
        return stock;
    }

    private static String key(Exchange exchange, String code) {
        return exchange.name() + "|" + code;
    }

    /// Build the static CNINFO PDF url from an announcement detail page link.
    ///
    /// <p>AKTools returns the detail page url, e.g.
    /// `http://www.cninfo.com.cn/new/disclosure/detail?stockCode=600000&announcementId=1225694357&...&announcementTime=2026-11-30`,
    /// while the binary lives at `http://static.cninfo.com.cn/finalpage/{date}/{announcementId}.PDF`.</p>
    private static String resolvePdfUrl(String detailUrl) {
        if (detailUrl == null || detailUrl.isBlank()) {
            return null;
        }
        final Matcher idMatcher = ANNOUNCEMENT_ID_PATTERN.matcher(detailUrl);
        final Matcher dateMatcher = ANNOUNCEMENT_DATE_PATTERN.matcher(detailUrl);
        if (idMatcher.find() && dateMatcher.find()) {
            return "http://static.cninfo.com.cn/finalpage/" + dateMatcher.group(1) + "/" + idMatcher.group(1) + ".PDF";
        }
        return detailUrl.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf") ? detailUrl : null;
    }

    private static String sha256(String text) {
        return sha256Hex(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            final MessageDigest digest = MessageDigest.getInstance("SHA-256");
            final byte[] hash = digest.digest(bytes);
            final StringBuilder builder = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                builder.append(String.format("%02x", b));
            }
            return builder.toString();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    /// Truncate text to fit a bounded varchar column.
    private static String compact(String text, int maxLength) {
        if (text == null || text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength - 16) + "...(truncated)";
    }

    /*################################## checkpoint ##################################*/

    /// Opens a checkpoint row for one phase.
    ///
    /// A previous attempt that crashed or failed left `status` in RUNNING/FAILED together with a
    /// `cursor` watermark, so the new attempt resumes after that watermark. A completed (DONE)
    /// phase resets the watermark and starts over; per-stock data checks then skip stored rows.
    private TaskHandle beginTask(SyncTaskType taskType) {
        return this.transactionTemplate.executeNoNull(Isolation.READ_COMMITTED, false, _ -> {
            StockSyncCheckpoint checkpoint = this.checkpointDao.findCheckpoint(taskType, ALL);
            final LocalDateTime now = LocalDateTime.now();
            if (checkpoint == null) {
                checkpoint = new StockSyncCheckpoint();
                checkpoint.taskType = taskType;
                checkpoint.targetKey = ALL;
                checkpoint.status = SyncStatus.RUNNING;
                checkpoint.startedTime = now;
                this.checkpointDao.save(checkpoint);
                return new TaskHandle(checkpoint.id, 0L, 0L);
            }
            final long id = checkpoint.id;
            final long resumeAfterId;
            final long doneBefore;
            if (checkpoint.status == SyncStatus.RUNNING || checkpoint.status == SyncStatus.FAILED) {
                resumeAfterId = parseCursor(checkpoint.cursor);
                doneBefore = checkpoint.doneCount;
            } else {
                resumeAfterId = 0L;
                doneBefore = 0L;
            }
            this.checkpointDao.updateCheckpointField(id, "status", SyncStatus.RUNNING);
            this.checkpointDao.updateCheckpointField(id, "startedTime", now);
            this.checkpointDao.updateCheckpointField(id, "errorMsg", "");
            if (resumeAfterId == 0L) {
                this.checkpointDao.updateCheckpointField(id, "cursor", null);
                this.checkpointDao.updateCheckpointField(id, "doneCount", 0L);
                this.checkpointDao.updateCheckpointField(id, "totalCount", 0L);
            }
            return new TaskHandle(id, resumeAfterId, doneBefore);
        });
    }

    /// Parses the persisted stock-id watermark; any malformed value falls back to a full phase.
    private static long parseCursor(String cursor) {
        long value = 0L;
        if (cursor != null) {
            try {
                value = Long.parseLong(cursor);
            } catch (NumberFormatException e) {
                LOG.warn("invalid checkpoint cursor '{}', restarting the phase from the beginning", cursor);
            }
        }
        return value;
    }

    private void finishTask(TaskHandle task, PhaseResult result, SyncSummary summary) {
        final SyncStatus status = result.failed == 0 ? SyncStatus.DONE : SyncStatus.FAILED;
        // checkpoint.errorMsg is varchar(1000); a failed full-market phase can list thousands of codes.
        final String joined;
        if (result.failedCodes.isEmpty()) {
            joined = "";
        } else {
            joined = String.join(",", result.failedCodes);
        }
        final String error = compact(joined, 1000);
        final long totalCount = result.total + result.skipped;
        final long doneCount = task.doneBefore + result.done;
        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
            this.checkpointDao.updateCheckpointField(task.id, "status", status);
            this.checkpointDao.updateCheckpointField(task.id, "totalCount", totalCount);
            this.checkpointDao.updateCheckpointField(task.id, "doneCount", doneCount);
            this.checkpointDao.updateCheckpointField(task.id, "errorMsg", error);
            this.checkpointDao.updateCheckpointField(task.id, "finishedTime", LocalDateTime.now());
        });
        if (result.failed > 0) {
            summary.failed += result.failed;
            synchronized (summary.failedCodes) {
                for (String code : result.failedCodes) {
                    if (summary.failedCodes.size() >= 500) {
                        break;
                    }
                    summary.failedCodes.add(code);
                }
            }
        }
    }

    /*################################## concurrency ##################################*/

    /// Stocks are taken in chunks of [STOCK_CHUNK_SIZE] ordered by id; a chunk runs concurrently and
    /// only a fully successful chunk advances the `cursor` watermark. A crash therefore loses at most
    /// one chunk, while the checkpoint never moves past a stock that was still in flight.
    private PhaseResult forEachStock(List<Stock> stocks, Consumer<Stock> action) {
        return forEachStock(null, stocks, action);
    }

    private PhaseResult forEachStock(TaskHandle task, List<Stock> stocks, Consumer<Stock> action) {
        final PhaseResult result = new PhaseResult();
        final long resumeAfterId;
        if (task == null) {
            resumeAfterId = 0L;
        } else {
            resumeAfterId = task.resumeAfterId;
        }
        final List<Stock> pending = new ArrayList<>(stocks.size());
        for (Stock stock : stocks) {
            if (stock.id > resumeAfterId) {
                pending.add(stock);
            } else {
                result.skipped++;
            }
        }
        pending.sort(Comparator.comparingLong(stock -> stock.id));
        result.total = pending.size();
        if (pending.isEmpty()) {
            return result;
        }
        long done = 0L;
        long cursor = resumeAfterId;
        boolean contiguous = true;
        for (int from = 0; from < pending.size(); from += STOCK_CHUNK_SIZE) {
            if (from > 0 && from % 100 == 0) {
                LOG.info("sync progress {}/{}", from, pending.size());
            }
            final int to = Math.min(from + STOCK_CHUNK_SIZE, pending.size());
            final List<Stock> chunk = pending.subList(from, to);
            final List<Callable<Boolean>> tasks = new ArrayList<>(chunk.size());
            for (Stock stock : chunk) {
                tasks.add(() -> {
                    try {
                        action.accept(stock);
                        return Boolean.TRUE;
                    } catch (Exception e) {
                        LOG.warn("sync stock {} failed: {}", stock.code, e.getMessage());
                        synchronized (result.failedCodes) {
                            if (result.failedCodes.size() < 500) {
                                result.failedCodes.add(stock.code);
                            }
                        }
                        return Boolean.FALSE;
                    }
                });
            }
            final long chunkDone = invokeChunk(tasks);
            done += chunkDone;
            if (contiguous && chunkDone == chunk.size()) {
                cursor = chunk.get(chunk.size() - 1).id;
                advanceCheckpoint(task, cursor, done);
            } else {
                // Keep processing later chunks, but never persist a watermark past a failed chunk.
                contiguous = false;
            }
        }
        result.done = done;
        result.failed = pending.size() - done;
        return result;
    }

    private long invokeChunk(List<Callable<Boolean>> tasks) {
        long ok = 0L;
        try {
            final List<Future<Boolean>> futures = this.stockPool.invokeAll(tasks);
            for (Future<Boolean> future : futures) {
                if (Boolean.TRUE.equals(future.get())) {
                    ok++;
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            ok = 0L;
        } catch (Exception e) {
            LOG.error("phase execution failed", e);
            ok = 0L;
        }
        return ok;
    }

    /// Persists the watermark after a fully successful chunk so a restart can resume after it.
    private void advanceCheckpoint(TaskHandle task, long cursor, long done) {
        if (task == null) {
            return;
        }
        final long doneCount = task.doneBefore + done;
        this.transactionTemplate.executeWithoutResult(Isolation.READ_COMMITTED, false, _ -> {
            this.checkpointDao.updateCheckpointField(task.id, "cursor", Long.toString(cursor));
            this.checkpointDao.updateCheckpointField(task.id, "doneCount", doneCount);
        });
    }

    /// Checkpoint row id plus the stock-id watermark a resumed attempt starts after.
    private record TaskHandle(long id, long resumeAfterId, long doneBefore) {
    }

    /// Mutable per-phase counters.
    private static final class PhaseResult {

        long total;

        long done;

        long failed;

        /// Stocks skipped because the checkpoint watermark already covered them.
        long skipped;

        final List<String> failedCodes = new ArrayList<>();

    }

}
