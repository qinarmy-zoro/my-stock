package io.zoro.stock.service;

import io.zoro.stock.SpringTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.boot.test.context.SpringBootTest.UseMainMethod.ALWAYS;

/// {@link StockService#syncAllStocks()} 集成测试。
@SpringBootTest(useMainMethod = ALWAYS)
public class StockServiceTests extends SpringTestSupport {


    @Transactional(propagation = Propagation.NEVER)
    @Test
    public void syncAllStocks(@Autowired StockService service) {
        service.syncAllStocks();
    }

}
