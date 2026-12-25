package com.myagent;

import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 研发协作后端启动入口。
 * 只扫描带 {@code @Mapper} 的接口，避免把业务接口误当成 Mapper。
 */
@SpringBootApplication
@MapperScan(basePackages = "com.myagent", annotationClass = Mapper.class)
@EnableAsync
public class MyagentApplication {

    /**
     * 启动 Spring Boot 应用。
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        // 启动容器，加载数据源、Flyway、Sa-Token 和业务 Bean。
        SpringApplication.run(MyagentApplication.class, args);
    }
}
