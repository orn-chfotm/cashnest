package com.cashnest.ai.dto;

import java.util.List;

/** GET /api/ai/usages 응답. */
public record AiUsagesResponse(List<AiUsageResponse> items) {
}
