package com.example.hospital.common;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 负责注册 MVC 请求拦截规则。判断哪条请求需要登录时，先看路径匹配，再看拦截器内部判断。 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /**
     * 在 {@code /api/**} 注册 AuthInterceptor，
     * 排除 /api/login 和 /api/ping。退出和查询本人信息仍在校验范围内。
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new AuthInterceptor())
                .addPathPatterns("/api/**")
                .excludePathPatterns("/api/login", "/api/ping");
    }
}
