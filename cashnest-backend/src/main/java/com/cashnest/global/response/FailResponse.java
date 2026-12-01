package com.cashnest.global.response;

import com.cashnest.global.error.code.ExceptionCode;
import java.util.List;

public record FailResponse(String code, String message, List<Detail> details) {

    public record Detail(String field, String reason) {
    }

    public FailResponse {
        details = List.copyOf(details);
    }

    public static FailResponse of(ExceptionCode exceptionCode) {
        return of(exceptionCode, List.of());
    }

    public static FailResponse of(ExceptionCode exceptionCode, List<Detail> details) {
        return new FailResponse(exceptionCode.getCode(), exceptionCode.getMessage(), details);
    }
}
