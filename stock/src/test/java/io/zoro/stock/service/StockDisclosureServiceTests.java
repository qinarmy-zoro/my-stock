package io.zoro.stock.service;

import io.zoro.stock.SpringTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.springframework.boot.test.context.SpringBootTest.UseMainMethod.ALWAYS;

/// {@link StockDisclosureService} 集成测试。
@SpringBootTest(useMainMethod = ALWAYS)
public class StockDisclosureServiceTests extends SpringTestSupport {


    @Test
    public void syncDisclosures(@Autowired StockDisclosureService service) {
        service.syncDisclosures();
    }

}
