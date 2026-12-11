package io.zoro.stock.config;

import io.army.generator.FieldGeneratorFactory;
import io.army.generator.StandaloneFieldGeneratorFactory;
import io.army.session.SyncSessionContext;
import io.army.session.SyncSessionFactory;
import io.army.spring.sync.ArmySyncLocalSessionTransactionManager;
import io.army.spring.sync.ArmySyncSessionFactoryBean;
import io.army.spring.sync.DefaultArmyTransactionTemplate;
import io.army.spring.sync.TransactionTemplate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;
import java.util.List;

/// **Army 同步会话工厂**与事务基础设施的 Spring 配置。
///
/// 注册的 Bean：
/// - `FieldGeneratorFactory` — 独立的 Snowflake ID 生成器
/// - `ArmySyncSessionFactoryBean` — 扫描 `io.zoro.stock.domain`，schema 为 `postgres.stock_db`
/// - `ArmySyncLocalTransactionManager` — 嵌套 / 伪事务支持
/// - `SyncSessionContext` — 注入 DAO 的 session 持有者
/// - `TransactionTemplate` — 供 Service 使用的编程式事务辅助工具
///
/// ### 示例：会话工厂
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
        final ArmySyncSessionFactoryBean factoryBean;
        factoryBean = ArmySyncSessionFactoryBean.create();

        factoryBean
                .setFactoryName("stock")
                .setDataSource(dataSource)
                .setPackagesToScan(List.of("io.zoro.stock.domain"))
                .setFieldGeneratorFactory(stockFieldGeneratorFactory())
        // .setFactoryAdviceCollection(List.of(new StockSessionFactoryAdvisor()))
        ;
        return factoryBean;
    }

    @Bean
    public ArmySyncLocalSessionTransactionManager stockSyncTransactionManager(SyncSessionFactory sessionFactory) {
        final ArmySyncLocalSessionTransactionManager manager;
        manager = ArmySyncLocalSessionTransactionManager.create(sessionFactory);

        manager.setNestedTransactionAllowed(true);
        manager.setValidateExistingTransaction(true);
        manager.setValidateExistingTransactionForSupports(true);

        return manager.setUseDataSourceTimeout(true)
                .setUseTransactionName(true)
                .setUseTransactionLabel(true);
    }

    @Bean
    public SyncSessionContext stockSyncSessionContext(ArmySyncLocalSessionTransactionManager manager) {
        return manager.getSessionContext();
    }

    @Bean
    public TransactionTemplate stockTransactionTemplate(ArmySyncLocalSessionTransactionManager manager) {
        return new DefaultArmyTransactionTemplate(manager, true);
    }
}
