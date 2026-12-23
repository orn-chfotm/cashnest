package com.cashnest.ledger.dto;

import com.querydsl.core.annotations.QueryProjection;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** GET /api/tags의 추천 태그. 거래에 붙은 횟수와 마지막으로 붙인 시각(UTC)을 함께 준다. */
public record TagSuggestionResponse(
        @Schema(example = "3")
        Long id,

        @Schema(example = "점심")
        String name,

        @Schema(description = "그 태그가 붙은 거래 수", example = "12")
        long usageCount,

        @Schema(description = "마지막으로 거래에 붙인 시각(UTC, ISO-8601)", example = "2026-12-14T03:30:00Z")
        Instant lastUsedAt
) {

    @QueryProjection
    public TagSuggestionResponse {
    }
}
