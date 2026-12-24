package com.example.hospital.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 从当前请求的 HttpSession 取登录用户，供服务层做数据范围校验。
 */
public final class SessionUser {

    public static final String KEY_UID = "uid";
    public static final String KEY_ROLE = "role";
    public static final String KEY_DEPT = "deptId";
    public static final String KEY_NAME = "displayName";

    /** 禁止创建实例，静态方法每次从当前请求读取身份，避免跨请求保存用户信息。 */
    private SessionUser() {
    }

    /**
     * 从 RequestContextHolder 找当前请求。脱离 Web 请求的线程没有上下文，
     * 抛 4010，定时任务不宜直接依赖它。
     */
    private static HttpServletRequest request() {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            throw new BizException(4010, "无请求上下文");
        }
        return attrs.getRequest();
    }

    /**
     * 将会话中的用户主键按 Number 转成 long，未登录抛 4011。
     * 写入 posted_by 等列时，操作者由服务器确定。
     */
    public static long uid() {
        Object v = request().getSession().getAttribute(KEY_UID);
        if (v == null) {
            throw new BizException(4011, "未登录");
        }
        return ((Number) v).longValue();
    }

    /** 把当前会话角色转成字符串。此方法本身不验证登录，外层拦截器负责先检查 uid。 */
    public static String role() {
        return String.valueOf(request().getSession().getAttribute(KEY_ROLE));
    }

    /**
     * 返回可空 Long。科室用户缺绑定会抛 4032，防止空值使 XML 跳过科室条件。
     * 其他角色通常得到 null。
     */
    public static Long deptId() {
        Object v = request().getSession().getAttribute(KEY_DEPT);
        if (v == null && hasRole("DEPT")) throw new BizException(4032, "当前账号未绑定科室");
        return v == null ? null : ((Number) v).longValue();
    }

    /** 将会话角色与可变参数逐项比较，任一匹配即可。用于按身份选择不同的数据范围和动作。 */
    public static boolean hasRole(String... roles) {
        String r = role();
        for (String role : roles) {
            if (role.equals(r)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 在 hasRole 返回 false 时抛 4030，中断后续服务和 SQL。它只判角色，
     * 校验本科室单据还要核对所属仓库或科室。
     */
    public static void requireRole(String... roles) {
        if (!hasRole(roles)) {
            throw new BizException(4030, "当前角色无权执行该操作");
        }
    }
}
