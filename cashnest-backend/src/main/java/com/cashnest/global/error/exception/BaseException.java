package com.cashnest.global.error.exception;

import com.cashnest.global.error.code.ExceptionCode;
import com.cashnest.global.response.FailResponse;
import java.util.List;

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

    // TODO 골격: 구현 단계에서 채운다
    public List<FailResponse.Detail> getDetails() {
        return List.of();
    }
}
