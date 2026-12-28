package com.cashnest.ai.service;

import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.dto.AiUsagesResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;

/** AI 사용량의 차감, 취소, 조회. */
@Service
public class AiUsageService {

    /** 이번 기간 사용량을 1회 차감한다. 한도에 닿았으면 429 예외를 던진다. */
    public AiUsageTicket consume(Long userId, AiFeature feature) {
        return new AiUsageTicket(userId, feature, LocalDate.EPOCH);
    }

    /** 차감 한 건을 취소한다. */
    public void cancel(AiUsageTicket ticket) {
    }

    /** 내 기능별 이번 기간 사용량을 돌려준다. */
    public AiUsagesResponse getUsages(Long userId) {
        return new AiUsagesResponse(List.of());
    }
}
