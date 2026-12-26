package com.myagent.auth;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpUtil;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Sa-Token 路由拦截。除健康检查和登录外，{@code /api/v1} 都要求已登录。
 */
@Configuration
public class SaTokenConfig implements WebMvcConfigurer {

    /**
     * 注册登录校验拦截器。
     *
     * @param registry 拦截器注册表
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 未登录访问受保护接口时，Sa-Token 抛出 NotLoginException。
        registry.addInterceptor(new SaInterceptor(handle -> {
                    // 跨域预检不校验登录，否则 React 开发服务器过不去。
                    if ("OPTIONS".equalsIgnoreCase(cn.dev33.satoken.context.SaHolder.getRequest().getMethod())) {
                        return;
                    }
                    // 其余业务请求必须已登录。
                    StpUtil.checkLogin();
                }))
                // 业务接口统一要求登录。
                .addPathPatterns("/api/v1/**")
                // 健康检查和登录本身必须匿名可访问。
                .excludePathPatterns("/api/v1/health", "/api/v1/auth/login");
    }
}
