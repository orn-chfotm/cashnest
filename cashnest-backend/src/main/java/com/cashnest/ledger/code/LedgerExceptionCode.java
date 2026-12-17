package com.cashnest.ledger.code;

import com.cashnest.global.error.code.ExceptionCode;
import org.springframework.http.HttpStatus;

public enum LedgerExceptionCode implements ExceptionCode {

    LEDGER_NOT_FOUND(HttpStatus.NOT_FOUND, "LEDGER_NOT_FOUND", "거래를 찾을 수 없습니다."),
    LEDGER_CATEGORY_TYPE_MISMATCH(HttpStatus.BAD_REQUEST, "LEDGER_CATEGORY_TYPE_MISMATCH",
            "거래 유형과 카테고리 유형이 다릅니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;

    LedgerExceptionCode(HttpStatus httpStatus, String code, String message) {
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
