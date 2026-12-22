package com.cashnest.global.response;

import com.cashnest.global.error.code.ExceptionCode;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 모든 실패 응답의 본문. */
public record FailResponse(
        @Schema(description = "오류 코드", example = "LEDGER_NOT_FOUND")
        String code,

        @Schema(description = "화면에 보여줄 수 있는 오류 설명", example = "거래를 찾을 수 없습니다.")
        String message,

        @Schema(description = "필드별 오류 이유. 입력값 검증 실패가 아니면 빈 배열이다.")
        List<Detail> details
) {

    /** 입력값 검증 실패의 필드 하나. */
    public record Detail(
            @Schema(description = "검증에 실패한 필드(요청 필드, 쿼리 파라미터 이름)", example = "amount")
            String field,

            @Schema(description = "실패 이유", example = "금액은 0원보다 커야 합니다.")
            String reason
    ) {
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
