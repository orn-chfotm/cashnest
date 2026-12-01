package com.cashnest.global.error;

public class ApplicationException extends BaseException {

    public ApplicationException(ExceptionCode exceptionCode) {
        super(exceptionCode);
    }

    public ApplicationException(ExceptionCode exceptionCode, Throwable cause) {
        super(exceptionCode, cause);
    }
}
