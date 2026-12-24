package com.example.hospital.common;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 创建类接口的轻量幂等保护。
 *
 * <p>前端在每次“一次用户动作”中复用同一个 {@code Idempotency-Key}。同一登录用户、
 * 同一路径和同一键在成功响应后的 TTL 内再次提交时，直接回放第一次的成功响应，不会
 * 再次创建单据；并发到达的重复请求会等待第一次请求完成后拿到同一份响应。</p>
 *
 * <p>仅缓存业务成功响应。业务校验失败不会缓存，用户修正表单后可以继续使用同一个键。
 * 当前为单实例内存实现，适合本课程原型；若部署多个后端实例，应替换为 Redis/数据库
 * 幂等表，并用持久化键保证进程重启后的重试仍幂等。</p>
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 20)
public class IdempotencyFilter extends OncePerRequestFilter {

    private static final String HEADER = "Idempotency-Key";
    private static final long SUCCESS_TTL_MS = TimeUnit.MINUTES.toMillis(30);
    private static final long WAIT_SECONDS = 25;
    private static final int MAX_KEY_LENGTH = 128;
    private static final Set<String> CREATE_PATHS = Set.of(
            "/api/receipts",
            "/api/requests",
            "/api/transfers",
            "/api/returns",
            "/api/consumptions",
            "/api/periods"
    );

    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<CacheKey, Entry> cache = new ConcurrentHashMap<>();

    /** 复用应用的 JSON 映射器，解析响应中的业务码以判断结果能否缓存。 */
    public IdempotencyFilter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 方法不为 POST、URI 不在建单集合、键缺失或空白时跳过。
     * 覆盖 receipts、requests、transfers、returns、consumptions、periods 六条 /api 路径。
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (!"POST".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!CREATE_PATHS.contains(request.getRequestURI())) {
            return true;
        }
        String key = request.getHeader(HEADER);
        return key == null || key.isBlank();
    }

    /**
     * 去空白后校验 128 字符上限，未登录交给后续认证。用 putIfAbsent 竞争同一键，
     * 首个请求包装响应、通知等待者，成功保留 30 分钟，失败移除。键未包含请求体，
     * 改变内容时必须更换键。
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String rawKey = request.getHeader(HEADER);
        if (rawKey == null || rawKey.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }
        String key = rawKey.trim();
        if (key.length() > MAX_KEY_LENGTH) {
            writeError(response, 4000, "幂等键长度不能超过 " + MAX_KEY_LENGTH + " 个字符");
            return;
        }
        HttpSession session = request.getSession(false);
        Object uid = session == null ? null : session.getAttribute(SessionUser.KEY_UID);
        if (uid == null) {
            // 交给 AuthInterceptor 统一返回“未登录”，不在过滤器里改变鉴权语义。
            filterChain.doFilter(request, response);
            return;
        }

        long now = System.currentTimeMillis();
        purgeExpired(now);
        CacheKey cacheKey = new CacheKey(String.valueOf(uid), request.getMethod(),
                request.getRequestURI(), request.getQueryString(), key);
        Entry mine = new Entry();
        Entry existing = cache.putIfAbsent(cacheKey, mine);
        if (existing != null) {
            replay(existing, response);
            return;
        }

        ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
        CachedResponse captured;
        try {
            filterChain.doFilter(request, wrapper);
            byte[] body = wrapper.getContentAsByteArray();
            captured = new CachedResponse(wrapper.getStatus(), wrapper.getContentType(),
                    wrapper.getCharacterEncoding(), body);
            wrapper.copyBodyToResponse();
        } catch (IOException | ServletException | RuntimeException | Error ex) {
            cache.remove(cacheKey, mine);
            mine.future.completeExceptionally(ex);
            throw ex;
        }

        boolean success = isSuccess(captured);
        mine.future.complete(captured);
        if (success) {
            mine.expiresAt = System.currentTimeMillis() + SUCCESS_TTL_MS;
        } else {
            // 业务失败不缓存：保留本次等待者收到的失败响应，但允许修正后重试。
            cache.remove(cacheKey, mine);
        }
    }

    /**
     * 等待首请求的 future，最多 25 秒，超时返回 4092。
     * 完成后按原状态码、媒体类型、编码和字节回写，避免再次建单。
     */
    private void replay(Entry entry, HttpServletResponse response) throws IOException {
        CachedResponse cached;
        try {
            cached = entry.future.get(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            writeError(response, 4092, "相同请求正在处理中，请稍后重试");
            return;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("等待幂等请求被中断", e);
        } catch (ExecutionException e) {
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            if (cause instanceof Error err) {
                throw err;
            }
            throw new IOException("相同请求处理失败", cause);
        }
        response.setStatus(cached.status());
        if (cached.contentType() != null) {
            response.setContentType(cached.contentType());
        }
        if (cached.characterEncoding() != null) {
            response.setCharacterEncoding(cached.characterEncoding());
        }
        response.getOutputStream().write(cached.body());
        response.flushBuffer();
    }

    /**
     * 同时要求 HTTP 2xx、响应体非空且 JSON 的 code 为 0。
     * 解析失败或业务失败均不能作为成功结果长期复用。
     */
    private boolean isSuccess(CachedResponse response) {
        if (response.status() < 200 || response.status() >= 300 || response.body().length == 0) {
            return false;
        }
        try {
            JsonNode body = objectMapper.readTree(response.body());
            return body != null && body.path("code").asInt(-1) == 0;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * 过滤器直接写 HTTP 200 的 UTF-8 JSON 错误对象。
     * 前端即使收到 200 也要检查业务码。
     */
    private void writeError(HttpServletResponse response, int code, String message) throws IOException {
        byte[] body = objectMapper.writeValueAsBytes(Result.error(code, message));
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getOutputStream().write(body);
        response.flushBuffer();
    }

    /** 只剔除 future 已完成且过期的记录，避免清除尚在执行的请求。清理由请求触发。 */
    private void purgeExpired(long now) {
        // 只有已完成且超过保留时间的记录才可清除，保留仍有请求等待结果的执行项。
        cache.entrySet().removeIf(e -> {
            Entry entry = e.getValue();
            return entry.future.isDone() && entry.expiresAt < now;
        });
    }

    /** 由用户、方法、路径、查询串和幂等键组成。两个用户即便选择同一个键也使用不同缓存项。 */
    private record CacheKey(String uid, String method, String uri, String query, String key) {
    }

    /** 保存 HTTP 状态、内容类型、字符编码和原始响应字节。重放时不再调用服务查询最新单据状态。 */
    private record CachedResponse(int status, String contentType, String characterEncoding, byte[] body) {
    }

    /** 同一个幂等键对应的执行记录。后续请求通过共享的完成结果等待首个请求结束。 */
    private static final class Entry {
        private final CompletableFuture<CachedResponse> future = new CompletableFuture<>();
        private volatile long expiresAt = Long.MAX_VALUE;
    }
}
