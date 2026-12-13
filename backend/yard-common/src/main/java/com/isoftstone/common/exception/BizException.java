package com.isoftstone.common.exception;

import com.isoftstone.common.api.ResultCode;

/**
 * Business exception carrying a stable result code. It is translated by
 * {@link GlobalExceptionHandler} into the unified {@code Result} envelope.
 */
public class BizException extends RuntimeException {

    private final int code;

    public BizException(String message) {
        this(ResultCode.CONFLICT.getCode(), message);
    }

    public BizException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BizException(int code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public static BizException badRequest(String message) {
        return new BizException(ResultCode.BAD_REQUEST.getCode(), message);
    }

    public static BizException notFound(String message) {
        return new BizException(ResultCode.NOT_FOUND.getCode(), message);
    }

    public static BizException conflict(String message) {
        return new BizException(ResultCode.CONFLICT.getCode(), message);
    }

    public static BizException unauthorized(String message) {
        return new BizException(ResultCode.UNAUTHORIZED.getCode(), message);
    }

    public static BizException unavailable(String message) {
        return new BizException(ResultCode.SERVICE_UNAVAILABLE.getCode(), message);
    }

    public int getCode() {
        return code;
    }
}
