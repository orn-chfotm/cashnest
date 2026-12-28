package com.cashnest.ai.service;

import com.cashnest.ai.domain.AiFeature;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

/** 사용량 행을 바꾸는 단계들. 각 단계는 별도 트랜잭션이어야 하므로 AiUsageService와 다른 Bean이다. */
@Component
public class AiUsageWriter {

    /** 한도 미만이면 1 늘리고 true를 돌려준다. */
    public boolean increment(Long userId, AiFeature feature, LocalDate periodStart, int limit) {
        return false;
    }

    /** 사용량 1인 행을 만들고 바로 flush한다. */
    public void insertFirst(Long userId, AiFeature feature, LocalDate periodStart) {
    }

    /** 차감한 행의 사용량을 0 밑으로 내려가지 않게 1 줄인다. */
    public void decrement(AiUsageTicket ticket) {
    }
}
