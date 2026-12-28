package com.cashnest.ai.dto;

import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.domain.AiPeriod;
import java.time.Instant;

/** GET /api/ai/usages 응답의 기능 하나. */
public record AiUsageResponse(AiFeature feature, AiPeriod period, int limit, int used, int remaining, Instant resetAt) {
}
