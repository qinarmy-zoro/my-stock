package io.zoro.stock.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/// {@link StockService#syncAllStocks()} 集成测试。
@SpringBootTest(useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
public class StockSyncServiceTests {


    @Transactional(propagation = Propagation.NEVER)
    @Test
    public void syncAllStocks(@Autowired StockService service) {
        service.syncAllStocks();
    }

}
