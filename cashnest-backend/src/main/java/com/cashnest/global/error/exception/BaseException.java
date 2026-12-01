package com.cashnest.global.error.exception;

import com.cashnest.global.error.code.ExceptionCode;

public abstract class BaseException extends RuntimeException {

    private final ExceptionCode exceptionCode;

    protected BaseException(ExceptionCode exceptionCode) {
        super(exceptionCode.getMessage());
        this.exceptionCode = exceptionCode;
    }

    protected BaseException(ExceptionCode exceptionCode, Throwable cause) {
        super(exceptionCode.getMessage(), cause);
        this.exceptionCode = exceptionCode;
    }

    public ExceptionCode getExceptionCode() {
        return exceptionCode;
    }
}
