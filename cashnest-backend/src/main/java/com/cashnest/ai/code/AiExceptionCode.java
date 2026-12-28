package com.cashnest.ai.code;

import com.cashnest.global.error.code.ExceptionCode;
import org.springframework.http.HttpStatus;

/** AI 공통 예외 코드. 상태와 문구는 구현 단계에서 채운다. */
public enum AiExceptionCode implements ExceptionCode {

    AI_USAGE_LIMIT_EXCEEDED(HttpStatus.INTERNAL_SERVER_ERROR, "AI_USAGE_LIMIT_EXCEEDED", "미구현"),
    AI_UNAVAILABLE(HttpStatus.INTERNAL_SERVER_ERROR, "AI_UNAVAILABLE", "미구현");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

    AiExceptionCode(HttpStatus httpStatus, String code, String message) {
        this.httpStatus = httpStatus;
        this.code = code;
        this.message = message;
    }

    @Override
    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    @Override
    public String getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return message;
    }
}
