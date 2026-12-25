package com.myagent;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 研发协作后端启动入口。
 * 扫描 {@code com.myagent} 下的 MyBatis Mapper。
 */
@SpringBootApplication
@MapperScan("com.myagent")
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
