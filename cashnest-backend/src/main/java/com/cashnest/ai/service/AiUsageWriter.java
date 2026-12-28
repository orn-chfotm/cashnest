package com.cashnest.ai.service;

import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.domain.AiUsage;
import com.cashnest.ai.repository.AiUsageQueryRepository;
import com.cashnest.ai.repository.AiUsageRepository;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 사용량 행을 바꾸는 단계들. 각 단계는 별도 트랜잭션이어야 하므로 AiUsageService와 다른 Bean이다. */
@Component
@RequiredArgsConstructor
public class AiUsageWriter {

    private final AiUsageRepository aiUsageRepository;
    private final AiUsageQueryRepository aiUsageQueryRepository;

    /** 한도 미만이면 1 늘리고 true를 돌려준다. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean increment(Long userId, AiFeature feature, LocalDate periodStart, int limit) {
        return aiUsageQueryRepository.incrementBelowLimit(userId, feature, periodStart, limit) == 1;
    }

    /** 사용량 1인 행을 만들고 바로 flush한다. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void insertFirst(Long userId, AiFeature feature, LocalDate periodStart) {
        aiUsageRepository.saveAndFlush(AiUsage.first(userId, feature, periodStart));
    }

    /** 차감한 행의 사용량을 0 밑으로 내려가지 않게 1 줄인다. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void decrement(AiUsageTicket ticket) {
        aiUsageQueryRepository.decrementAboveZero(ticket.userId(), ticket.feature(), ticket.periodStart());
    }
}
