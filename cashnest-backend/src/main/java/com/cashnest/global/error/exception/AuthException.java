package com.cashnest.global.error.exception;

import com.cashnest.global.error.code.ExceptionCode;

public class AuthException extends BaseException {

    public AuthException(ExceptionCode exceptionCode) {
        super(exceptionCode);
    }

    public AuthException(ExceptionCode exceptionCode, Throwable cause) {
        super(exceptionCode, cause);
    }
}
