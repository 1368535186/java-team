package com.myagent.auth;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 允许本地 React 处理台跨域访问后端接口。
 */
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    /**
     * 放开本地前端开发地址，方便 IDEA 分别启动前后端。
     *
     * @param registry CORS 注册表
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // 业务接口允许本地 React 开发服务器访问。
        registry.addMapping("/api/v1/**")
                // 只放开本机前端地址，避免任意站点调用。
                .allowedOrigins("http://localhost:5173", "http://127.0.0.1:5173")
                // 处理台会用到的方法。
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                // 允许带上登录令牌和 JSON 内容类型。
                .allowedHeaders("Authorization", "Content-Type")
                // 前端需要读取业务响应头时也能拿到。
                .exposedHeaders("Authorization")
                // 预检结果缓存一小时，减少重复 OPTIONS。
                .maxAge(3600);
        // 示例列表页也允许本地前端打开。
        registry.addMapping("/sample/**")
                // 示例页面同样只给本机前端。
                .allowedOrigins("http://localhost:5173", "http://127.0.0.1:5173")
                // 示例页面只读。
                .allowedMethods("GET", "OPTIONS");
    }
}
