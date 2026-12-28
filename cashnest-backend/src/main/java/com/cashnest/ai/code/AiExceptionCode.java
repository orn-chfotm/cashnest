package com.cashnest.ai.code;

import com.cashnest.global.error.code.ExceptionCode;
import org.springframework.http.HttpStatus;

/** AI 공통 예외 코드. */
public enum AiExceptionCode implements ExceptionCode {

    AI_USAGE_LIMIT_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "AI_USAGE_LIMIT_EXCEEDED", "AI 사용 한도를 초과했습니다."),
    AI_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE", "AI 응답을 받지 못했습니다. 잠시 후 다시 시도해주세요.");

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
