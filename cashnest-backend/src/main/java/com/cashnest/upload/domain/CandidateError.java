package com.cashnest.upload.domain;

import io.swagger.v3.oas.annotations.media.Schema;

/** 후보의 필드 하나에서 난 오류. */
public record CandidateError(
        @Schema(description = "후보의 필드 이름", example = "ledgerDate")
        String field,

        @Schema(example = "'12월 삼일'은 날짜로 읽을 수 없습니다.")
        String reason
) {
}
