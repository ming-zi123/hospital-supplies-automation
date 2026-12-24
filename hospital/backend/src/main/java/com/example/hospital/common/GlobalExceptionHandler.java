package com.example.hospital.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 全局异常处理。
 * 把数据库约束违反翻译成可读信息，答辩时能直接对应报告表 6 的"约束及保障位置"。
 * 同时覆盖 Spring MVC 在进入业务方法前后抛出的参数/路由/媒体类型/空请求体异常，
 * 避免这些本应属于调用方错误的请求落入兜底分支被误报为 5000 系统异常。
 * 所有响应保持项目既有风格：HTTP 200 + Result{code,message,data}。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 取业务异常的 code 和 message，保留库存不足、跨科室访问等具体原因。
     * 抛出点在业务方法中。
     */
    @ExceptionHandler(BizException.class)
    public Result<Void> handleBiz(BizException e) {
        return Result.error(e.getCode(), e.getMessage());
    }

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    /** 将重复键冲突归为 4090。可能涉及耗材编码、业务单号或重复明细，排查时要查具体唯一键。 */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicate(DuplicateKeyException e) {
        return Result.error(4090, "数据已存在，请核对编码、单号或明细是否重复");
    }

    /**
     * 将数据完整性异常归为 4091。检查数量、金额、外键和 CHECK 约束，
     * 不把原始 SQL 异常直接传给前端。
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public Result<Void> handleIntegrity(DataIntegrityViolationException e) {
        return Result.error(4091, "数据不符合完整性约束，请核对数量、金额及关联记录");
    }

    /** 请求体无法读取：空请求体、字面量 null、非法 JSON、JSON 字段类型不匹配等 */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleInput(HttpMessageNotReadableException e) {
        if (isEmptyBody(e)) {
            return Result.error(4000, "请求体不能为空，请提交完整的 JSON 数据");
        }
        return Result.error(4000, "请求格式错误，请检查日期、数量和字段类型");
    }

    /** 沿异常原因链检查消息，寻找缺少请求体等提示。它只帮助选择错误文案，不会重新读取请求流。 */
    private boolean isEmptyBody(HttpMessageNotReadableException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            String msg = t.getMessage();
            if (msg != null && (msg.contains("Required request body is missing")
                    || msg.contains("No content to map due to end-of-input"))) {
                return true;
            }
        }
        return false;
    }

    /** 缺少必填查询参数（如 POST /api/periods 未带 month） */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public Result<Void> handleMissingParam(MissingServletRequestParameterException e) {
        return Result.error(4000, "缺少请求参数：" + e.getParameterName());
    }

    /** 其它请求绑定错误（缺少必填请求头、参数绑定失败等） */
    @ExceptionHandler(ServletRequestBindingException.class)
    public Result<Void> handleBinding(ServletRequestBindingException e) {
        return Result.error(4000, "请求参数缺失或格式错误，请核对必填参数与请求头");
    }

    /** 路径/查询参数类型不匹配（如 /api/requests/abc 中 id 不是数字） */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public Result<Void> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return Result.error(4000, "请求参数格式错误：" + e.getName());
    }

    /** 路由或静态资源不存在（未知的 /api/... 路径） */
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public Result<Void> handleNotFound(Exception e) {
        return Result.error(4044, "请求的接口或资源不存在，请核对请求路径");
    }

    /** 请求方法不支持（如对只接受 POST 的接口发 GET） */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public Result<Void> handleMethodNotSupported(HttpRequestMethodNotSupportedException e) {
        return Result.error(4050, "请求方法不支持：" + e.getMethod());
    }

    /** 请求内容类型不支持（如向 JSON 接口发送 text/plain） */
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public Result<Void> handleMediaTypeNotSupported(HttpMediaTypeNotSupportedException e) {
        return Result.error(4150, "不支持的请求内容类型，请使用 application/json 提交 JSON 数据");
    }

    /** 客户端 Accept 头无法满足（如只接受 text/plain 而接口只返回 JSON） */
    @ExceptionHandler(HttpMediaTypeNotAcceptableException.class)
    public Result<Void> handleMediaTypeNotAcceptable(HttpMediaTypeNotAcceptableException e) {
        return Result.error(4060, "不支持的响应内容类型，请接受 application/json");
    }

    /** 记录意外异常并返回 5000。前端只获得概括信息，具体调用栈应在服务端日志中追踪。 */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleOther(Exception e) {
        log.error("业务请求失败", e);
        return Result.error(5000, "系统异常，请联系管理员查看后台日志");
    }
}
