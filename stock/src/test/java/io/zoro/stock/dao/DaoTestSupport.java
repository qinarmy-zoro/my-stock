package io.zoro.stock.dao;

import io.zoro.stock.SpringTestSupport;

import io.zoro.stock.domain.Exchange;
import io.zoro.stock.domain.Stock;
import io.zoro.stock.domain.StockStatus;

import java.util.UUID;

/// DAO 集成测试的共享夹具。
///
/// DAO 测试类继承本类以获得夹具方法；本类不参与 Spring 上下文，也不绑定事务。
abstract class DaoTestSupport extends SpringTestSupport {


    DaoTestSupport() {
    }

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
