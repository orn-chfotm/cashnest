package com.cashnest.global.response;

import io.swagger.v3.oas.annotations.media.Schema;

/** 본문이 있는 모든 성공 응답을 감싼다. */
public record SuccessResponse<T>(
        @Schema(description = "응답 데이터")
        T data
) {

    public static <T> SuccessResponse<T> of(T data) {
        return new SuccessResponse<>(data);
    }
}
