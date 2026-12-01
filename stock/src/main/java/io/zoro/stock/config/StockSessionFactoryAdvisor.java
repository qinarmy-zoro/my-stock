package io.zoro.stock.config;

import io.army.advice.FactoryAdvice;
import io.army.session.SessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/// `FactoryAdvice` executed **after the Army session factory is initialized**.
///
/// <p>The stock module needs no seeded data, so this advice only logs the initialization
/// result. Keeping the advice in place makes it easy to add bootstrap logic later.</p>
final class StockSessionFactoryAdvisor implements FactoryAdvice {

    private static final Logger LOG = LoggerFactory.getLogger(StockSessionFactoryAdvisor.class);

    @Override
    public void afterInitialize(SessionFactory sessionFactory) {
        LOG.info("Army session factory {} initialized, stock_db schema ready",
                sessionFactory.name());
    }

}
