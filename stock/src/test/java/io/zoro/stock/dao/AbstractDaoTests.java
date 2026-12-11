package io.zoro.stock.dao;

import io.zoro.stock.StockApp;
import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockStatus;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.Rollback;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/// 所有 **DAO 集成测试**的基类。
///
/// 每个测试都在事务中运行，结束后回滚，因此夹具数据不会
/// 泄漏到真实数据库，每个测试类都可以无限次重复执行。
///
/// ### 夹具约定
/// - 交易所使用 `SHSE` 并搭配随机代码，使夹具不与真实市场数据冲突
/// - `save` 会填充 Snowflake id，因此插入后即可直接引用夹具
@SpringBootTest(classes = StockApp.class,
        useMainMethod = SpringBootTest.UseMainMethod.ALWAYS)
@Transactional
@Rollback
public abstract class AbstractDaoTests {

    /// 不会与真实市场代码冲突的随机股票代码后缀。
    protected static String uniqueCode() {
        final String code;
        code = "T" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        return code;
    }

    /// 最小的合法 `stock` 夹具，`issue_price` 有意留空。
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
