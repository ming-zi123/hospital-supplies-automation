package com.example.hospital.common;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录拦截：登录和连通性检查由 WebConfig 放行，预检请求在这里放行，其余受保护请求必须有 uid。
 */
public class AuthInterceptor implements HandlerInterceptor {

    /**
     * OPTIONS 预检直接通过。其他受保护请求从会话读取 uid，缺失抛 4011，
     * 有值返回 true 才会进入控制器。这里不重新查询用户表。
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        Object uid = request.getSession().getAttribute(SessionUser.KEY_UID);
        if (uid == null) {
            throw new BizException(4011, "未登录或会话已过期");
        }
        return true;
    }
}
