package io.zoro.stock;

import io.zoro.stock.service.StockCandleService;
import io.zoro.stock.service.StockService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component("dataPullRunner")
public class DataPullRunner implements ApplicationRunner {

    private final StockService stockService;

    private final StockCandleService stockCandleService;

    public DataPullRunner(StockService stockService, StockCandleService stockCandleService) {
        this.stockService = stockService;
        this.stockCandleService = stockCandleService;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        this.stockService.syncAllStocks();
        this.stockCandleService.syncCandles();
    }


}
