package com.xingnang.exception;

public class BizException extends RuntimeException {

    private final int status;
    private final Object data;

    public BizException(int status, String message) {
        this(status, message, null);
    }

    public BizException(int status, String message, Object data) {
        super(message);
        this.status = status;
        this.data = data;
    }

    public int getStatus() {
        return status;
    }

    public Object getData() {
        return data;
    }
}
