package io.zoro.stock.dao;

import io.zoro.stock.StockApp;
import io.zoro.stock.config.StockSyncBootstrap;
import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockStatus;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/// Base class for all **DAO integration tests**.
///
/// <p>Each test runs inside a transaction that is rolled back afterwards, so fixture rows never
/// leak into the real database and every test class can be replayed indefinitely.</p>
///
/// <p>{@link StockSyncBootstrap} is replaced by a mock, otherwise the context refresh would
/// submit the three-step synchronization pipeline and touch the real database and AKTools.</p>
///
/// ### Fixture conventions
/// - exchange `SHSE` plus a random code keeps fixtures clear of real market data
/// - `save` populates the Snowflake id, so fixtures can be referenced right after insertion
@SpringBootTest(classes = StockApp.class,
        useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
@Transactional
@Rollback
public abstract class AbstractDaoTests {

    /// Replaces the startup sync runner so context refresh never reaches AKTools.
    @MockitoBean
    protected StockSyncBootstrap stockSyncBootstrap;

    /// Random ticker suffix that cannot collide with real market codes.
    protected static String uniqueCode() {
        final String code;
        code = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        return code;
    }

    /// Minimal valid `stock` fixture, `issue_price` intentionally left null.
    protected static Stock newStock(String code) {
        final Stock stock;
        stock = new Stock();
        stock.exchange = Exchange.SH;
        stock.code = code;
        stock.name = "dao-test-" + code;
        stock.status = StockStatus.NORMAL;
        return stock;
    }

}
