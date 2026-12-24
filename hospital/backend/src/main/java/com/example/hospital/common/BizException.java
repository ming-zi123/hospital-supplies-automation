package com.example.hospital.common;

/**
 * 业务校验失败。抛出后由 GlobalExceptionHandler 转换为带业务码的响应，
 * 并触发当前事务回滚（RuntimeException）。
 */
public class BizException extends RuntimeException {

    private final int code;

    /** 使用默认业务码 4000 封装提示信息，适合无需单独区分错误类型的校验失败。 */
    public BizException(String message) {
        this(4000, message);
    }

    /** 把提示交给父类保存，并保留业务码，供全局处理器生成前端响应。 */
    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    /** 返回构造器中保存的整数业务码，供 handleBiz 原样传递给客户端。 */
    public int getCode() {
        return code;
    }
}
