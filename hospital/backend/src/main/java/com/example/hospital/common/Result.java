package com.example.hospital.common;

/**
 * 统一响应体。code=0 表示成功，其余为业务错误码。
 */
public class Result<T> {

    private int code;
    private String message;
    private T data;

    /** 保留无参构造入口，使用时仍需设置响应字段才能表达完整的业务结果。 */
    public Result() {
    }

    /** 一次写入业务码、提示和泛型数据，供成功与失败响应共用。 */
    public Result(int code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    /** 用泛型参数承载实际结果，返回成功码和 ok 文本。列表、单据详情及单个字符串均复用这一包装。 */
    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "ok", data);
    }

    /** 无参成功响应将 data 设为空，适合提交请领、退出登录等无需回传内容的请求。 */
    public static Result<Void> ok() {
        return new Result<>(0, "ok", null);
    }

    /** 以输入的业务码和消息创建失败结果，data 置空。异常处理器和幂等过滤器共用此格式。 */
    public static <T> Result<T> error(int code, String message) {
        return new Result<>(code, message, null);
    }

    /** 读取业务状态码。序列化后前端用它区分成功、会话过期和业务拒绝。 */
    public int getCode() {
        return code;
    }

    /** 修改当前对象的业务码，普通业务通常通过静态工厂一次构造完整结果。 */
    public void setCode(int code) {
        this.code = code;
    }

    /** 读取给调用方的说明文本。错误分支由异常处理器决定哪些信息适合返回。 */
    public String getMessage() {
        return message;
    }

    /** 覆盖当前提示文字，不改变状态码和 data，也不会写数据库。 */
    public void setMessage(String message) {
        this.message = message;
    }

    /** 读取泛型载荷，序列化为响应的 data 属性。具体类型由控制器的返回声明决定。 */
    public T getData() {
        return data;
    }

    /** 替换当前载荷。它只改变响应对象，不会自动把业务对象持久化。 */
    public void setData(T data) {
        this.data = data;
    }
}
