package io.zoro.stock;

import io.zoro.stock.support.AkToolsProperties;
import io.zoro.stock.support.MinioProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

/// **股票数据提取应用**的入口。
///
/// ### 职责
/// - 使用数据源（Army + PostgreSQL）启动 Spring Boot

@SpringBootApplication
@EnableConfigurationProperties({AkToolsProperties.class, MinioProperties.class})
public class StockApp {

    static void main(String[] args) {
        SpringApplication.run(StockApp.class, args);
    }
}
