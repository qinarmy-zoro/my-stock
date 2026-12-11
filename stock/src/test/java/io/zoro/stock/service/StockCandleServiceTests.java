package io.zoro.stock.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/// {@link StockCandleService} 集成测试。
@SpringBootTest(useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
public class StockCandleServiceTests {


    @Test
    public void syncCandles(@Autowired StockCandleService service) {
        service.syncCandles();
    }


}
