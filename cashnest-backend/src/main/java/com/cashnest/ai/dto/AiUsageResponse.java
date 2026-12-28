package com.cashnest.ai.dto;

import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.domain.AiPeriod;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** GET /api/ai/usages 응답의 기능 하나. */
public record AiUsageResponse(
        @Schema(example = "CHAT")
        AiFeature feature,

        @Schema(description = "사용량을 세는 기간 단위", example = "DAY")
        AiPeriod period,

        @Schema(description = "기간 한도", example = "30")
        int limit,

        @Schema(description = "이번 기간 사용량. 처리 중인 요청을 포함한다.", example = "3")
        int used,

        @Schema(description = "남은 횟수. 사용량이 한도보다 크면 0", example = "27")
        int remaining,

        @Schema(description = "다음 기간이 시작하는 시각(Asia/Seoul 00:00의 UTC 표기)", example = "2026-12-27T15:00:00Z")
        Instant resetAt
) {
}
