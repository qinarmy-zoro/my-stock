package io.zoro.stock.service;

import io.zoro.stock.StockApp;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/// {@link StockSyncService#syncAllStocks()} 集成测试。
@SpringBootTest(classes = StockApp.class,
        useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)

public class StockSyncServiceTests {


    @Transactional(propagation = Propagation.NEVER)
    @Test
    public void syncAllStocks(@Autowired StockSyncService service) {
        service.syncAllStocks();
    }

}
