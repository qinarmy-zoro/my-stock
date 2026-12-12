package io.zoro.stock.service;

import io.zoro.stock.SpringTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.springframework.boot.test.context.SpringBootTest.UseMainMethod.ALWAYS;

/// {@link StockCandleService} 集成测试。
@SpringBootTest(useMainMethod = ALWAYS)
public class StockCandleServiceTests extends SpringTestSupport {



    @Test
    public void syncCandles(@Autowired StockCandleService service) {
        service.syncCandles();
    }


}
