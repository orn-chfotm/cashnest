package com.cashnest.global.error.exception;

import com.cashnest.global.error.code.ExceptionCode;
import com.cashnest.global.response.FailResponse;
import java.util.List;

public abstract class BaseException extends RuntimeException {

    private final ExceptionCode exceptionCode;
    private final List<FailResponse.Detail> details;

    protected BaseException(ExceptionCode exceptionCode) {
        super(exceptionCode.getMessage());
        this.exceptionCode = exceptionCode;
        this.details = List.of();
    }

    protected BaseException(ExceptionCode exceptionCode, Throwable cause) {
        super(exceptionCode.getMessage(), cause);
        this.exceptionCode = exceptionCode;
        this.details = List.of();
    }

    protected BaseException(ExceptionCode exceptionCode, List<FailResponse.Detail> details) {
        super(exceptionCode.getMessage());
        this.exceptionCode = exceptionCode;
        this.details = List.copyOf(details);
    }

    public ExceptionCode getExceptionCode() {
        return exceptionCode;
    }

    /** 응답의 {@code details}. 없으면 빈 목록이다. */
    public List<FailResponse.Detail> getDetails() {
        return details;
    }
}
