package com.cashnest.ai.service;

import com.cashnest.ai.domain.AiFeature;
import java.time.LocalDate;

/** 차감 한 건의 식별 값. 취소할 때 차감한 기간의 행을 그대로 찾는다. */
public record AiUsageTicket(Long userId, AiFeature feature, LocalDate periodStart) {
}
