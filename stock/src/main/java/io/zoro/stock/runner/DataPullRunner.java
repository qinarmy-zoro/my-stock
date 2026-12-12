package io.zoro.stock.runner;

import io.zoro.stock.service.StockCandleService;
import io.zoro.stock.service.StockDisclosureService;
import io.zoro.stock.service.StockService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component("dataPullRunner")
public class DataPullRunner implements ApplicationRunner {

    private final StockService stockService;

    private final StockCandleService stockCandleService;

    private final StockDisclosureService stockDisclosureService;

    public DataPullRunner(StockService stockService, StockCandleService stockCandleService,
                          StockDisclosureService stockDisclosureService) {
        this.stockService = stockService;
        this.stockCandleService = stockCandleService;
        this.stockDisclosureService = stockDisclosureService;
    }

    @Override
    public void run(ApplicationArguments args) {
        this.stockService.syncAllStocks();
        this.stockCandleService.syncCandles();
        this.stockDisclosureService.syncDisclosures();
    }


}
