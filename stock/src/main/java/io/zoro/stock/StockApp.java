package io.zoro.stock;

import io.zoro.stock.support.AkToolsProperties;
import io.zoro.stock.support.StockSyncProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/// Entry point of the **stock data extraction application**.
///
/// ### Responsibilities
/// - Bootstrap Spring Boot with datasource (Army + PostgreSQL) and web layer
/// - Expose manual synchronization endpoints under `/api/sync`
///
/// @see io.zoro.stock.web.StockSyncController
@SpringBootApplication
@EnableConfigurationProperties({AkToolsProperties.class, StockSyncProperties.class})
public class StockApp {

    public static void main(String[] args) {
        SpringApplication.run(StockApp.class, args);
    }

}
