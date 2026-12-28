package com.cashnest.ai.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** GET /api/ai/usages 응답. */
public record AiUsagesResponse(
        @Schema(description = "모든 기능의 사용량. UPLOAD_SCAN, REPORT, CHAT 순서")
        List<AiUsageResponse> items
) {
}
