package io.zoro.stock.config;

import io.army.generator.FieldGeneratorFactory;
import io.army.generator.StandaloneFieldGeneratorFactory;
import io.army.session.SyncSessionContext;
import io.army.session.SyncSessionFactory;
import io.army.spring.sync.ArmySyncLocalTransactionManager;
import io.army.spring.sync.ArmySyncSessionFactoryBean;
import io.army.spring.sync.DefaultArmyTransactionTemplate;
import io.army.spring.sync.TransactionTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.util.List;

/// Spring configuration for the **Army synchronous session factory** and transaction infrastructure.
///
/// <p>Registered beans:</p>
/// - `FieldGeneratorFactory` — standalone Snowflake ID generator
/// - `ArmySyncSessionFactoryBean` — scans `io.zoro.stock.domain`, schema `postgres.stock_db`
/// - `ArmySyncLocalTransactionManager` — nested / pseudo transaction support
/// - `SyncSessionContext` — session holder injected into DAOs
/// - `TransactionTemplate` — programmatic transaction helper used by services
///
/// ### Example: session factory
/// ```java
/// factoryBean.setFactoryName("stock-sync")
///         .setDataSource(dataSource)
///         .setPackagesToScan(List.of("io.zoro.stock.domain"))
///         .setFieldGeneratorFactory(stockFieldGeneratorFactory())
///         .setSchema("postgres", "stock_db");
/// ```
@Configuration
public class DataSourceConfiguration {

    @Bean
    public FieldGeneratorFactory stockFieldGeneratorFactory() {
        return StandaloneFieldGeneratorFactory.getInstance();
    }

    @Bean
    public ArmySyncSessionFactoryBean stockSyncSessionFactory(DataSource dataSource) {
        final ArmySyncSessionFactoryBean factoryBean = ArmySyncSessionFactoryBean.create();
        factoryBean
                .setFactoryName("stock-sync")
                .setDataSource(dataSource)
                .setPackagesToScan(List.of("io.zoro.stock.domain"))
                .setFieldGeneratorFactory(stockFieldGeneratorFactory())
                .setSchema("postgres", "stock_db")
                .setFactoryAdviceCollection(List.of(new StockSessionFactoryAdvisor()));
        return factoryBean;
    }

    @Bean
    public ArmySyncLocalTransactionManager stockSyncTransactionManager(SyncSessionFactory sessionFactory) {
        final ArmySyncLocalTransactionManager manager = ArmySyncLocalTransactionManager.create(sessionFactory);
        manager.setNestedTransactionAllowed(true);
        return manager.setUseDataSourceTimeout(true)
                .setUseTransactionName(true)
                .setUseTransactionLabel(true)
                .setPseudoTransactionAllowed(true);
    }

    @Bean
    public SyncSessionContext stockSyncSessionContext(ArmySyncLocalTransactionManager manager) {
        return manager.getSessionContext();
    }

    @Bean
    public TransactionTemplate stockTransactionTemplate(ArmySyncLocalTransactionManager manager) {
        return new DefaultArmyTransactionTemplate(manager, true);
    }

}
