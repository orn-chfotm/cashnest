package com.cashnest.category.code;

import com.cashnest.global.error.code.ExceptionCode;
import org.springframework.http.HttpStatus;

public enum CategoryExceptionCode implements ExceptionCode {

    CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "카테고리를 찾을 수 없습니다."),
    CATEGORY_IN_USE(HttpStatus.CONFLICT, "CATEGORY_IN_USE",
            "이 카테고리를 쓰는 거래가 있습니다. 거래를 옮기거나 함께 삭제해주세요."),
    CATEGORY_LAST_IN_TYPE(HttpStatus.CONFLICT, "CATEGORY_LAST_IN_TYPE", "유형마다 카테고리가 하나 이상 있어야 합니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

    CategoryExceptionCode(HttpStatus httpStatus, String code, String message) {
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
