package com.example.hospital.system;

import com.example.hospital.common.BizException;
import com.example.hospital.common.Result;
import com.example.hospital.common.SessionUser;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 登录和当前身份查询。这里直接访问 SystemMapper，没有单独的登录服务类。
 * 用户账号和 MySQL 连接账号属于两个层次。
 */
@RestController
@RequestMapping("/api")
public class AuthController {

    private final SystemMapper systemMapper;

    /** 注入用户与组织查询接口，用于验证登录身份及获取仓库、科室资料。 */
    public AuthController(SystemMapper systemMapper) {
        this.systemMapper = systemMapper;
    }

    /** 接收登录名与口令两个请求字段。口令只用于当前校验，返回对象通过 profile 筛选字段。 */
    public record LoginReq(String loginName, String password) {
    }

    /** 返回 pong，不查询数据库。它能说明 HTTP 服务响应，不能证明账号或库存查询正常。 */
    @GetMapping("/ping")
    public Result<String> ping() {
        return Result.ok("pong");
    }

    /**
     * 先查登录名及可选科室，再检查账号存在、启用状态和摘要。
     * 验证通过把用户编号、角色、科室和显示名写入会话，返回筛选后的资料。
     * 登录名或摘要不匹配返回 4012，停用返回 4013。
     */
    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody LoginReq req, HttpSession session) {
        if (req == null || req.loginName() == null || req.password() == null) {
            throw new BizException("请输入账号与口令");
        }
        Map<String, Object> user = systemMapper.findUserByLogin(req.loginName());
        if (user == null) {
            throw new BizException(4012, "账号或口令错误");
        }
        if (!"ENABLED".equals(user.get("status"))) {
            throw new BizException(4013, "账号已停用");
        }
        String hash = sha256(req.password());
        if (!hash.equalsIgnoreCase(String.valueOf(user.get("passwordHash")))) {
            throw new BizException(4012, "账号或口令错误");
        }
        session.setAttribute(SessionUser.KEY_UID, ((Number) user.get("id")).longValue());
        session.setAttribute(SessionUser.KEY_ROLE, user.get("role"));
        session.setAttribute(SessionUser.KEY_DEPT, user.get("departmentId"));
        session.setAttribute(SessionUser.KEY_NAME, user.get("displayName"));
        return Result.ok(profile(user));
    }

    /**
     * 使当前 HttpSession 失效。随后访问受保护接口需要重新建立登录会话，
     * 不删除 app_user。
     */
    @PostMapping("/logout")
    public Result<Void> logout(HttpSession session) {
        session.invalidate();
        return Result.ok();
    }

    /** 从已有会话读取身份字段并返回，用于刷新页面时恢复用户上下文。它不重新比对密码或查询目录。 */
    @GetMapping("/me")
    public Result<Map<String, Object>> me(HttpSession session) {
        Map<String, Object> user = new LinkedHashMap<>();
        user.put("id", SessionUser.uid());
        user.put("role", SessionUser.role());
        user.put("displayName", session.getAttribute(SessionUser.KEY_NAME));
        user.put("departmentId", SessionUser.deptId());
        return Result.ok(user);
    }

    /** 把会话科室编号交给 SQL。绑定科室时只能列该科室库房，其他账号可看到更宽的列表。 */
    @GetMapping("/warehouses")
    public Result<List<Map<String, Object>>> warehouses() {
        return Result.ok(systemMapper.listWarehouses(SessionUser.deptId()));
    }

    /** 取所有科室作为基础选项。列出科室不代表获准读取任意科室单据。 */
    @GetMapping("/departments")
    public Result<List<Map<String, Object>>> departments() {
        return Result.ok(systemMapper.listDepartments());
    }

    /** 组装可返回给页面的身份字段，避免把 Mapper 读取的口令摘要随整行返回。 */
    private Map<String, Object> profile(Map<String, Object> user) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", user.get("id"));
        out.put("loginName", user.get("loginName"));
        out.put("displayName", user.get("displayName"));
        out.put("role", user.get("role"));
        out.put("departmentId", user.get("departmentId"));
        out.put("deptName", user.get("deptName"));
        return out;
    }

    /**
     * 将输入按指定字符编码计算 SHA-256 并转十六进制字符串，供登录比较。当前项目是课程演示，
     * 正式部署应改用带盐的慢哈希。
     */
    private String sha256(String raw) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16));
                sb.append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new BizException(5001, "口令摘要算法不可用");
        }
    }
}
