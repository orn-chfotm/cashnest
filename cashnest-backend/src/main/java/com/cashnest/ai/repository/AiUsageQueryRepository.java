package com.cashnest.ai.repository;

import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.domain.AiUsage;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/** AI 사용량의 QueryDSL 쿼리. */
public interface AiUsageQueryRepository {

    /**
     * 사용량이 {@code limit} 미만이면 1 늘리고 수정 시각을 바꾸는 벌크 UPDATE. 영속성 컨텍스트를 비운다.
     *
     * @return 바뀐 행 수. 행이 없거나 한도에 닿았으면 0
     */
    long incrementBelowLimit(Long userId, AiFeature feature, LocalDate periodStart, int limit);

    /**
     * 사용량이 0보다 크면 1 줄이고 수정 시각을 바꾸는 벌크 UPDATE. 영속성 컨텍스트를 비운다.
     *
     * @return 바뀐 행 수
     */
    long decrementAboveZero(Long userId, AiFeature feature, LocalDate periodStart);

    /** 그 기간의 사용량 행이 있는지 확인한다. */
    boolean exists(Long userId, AiFeature feature, LocalDate periodStart);

    /** 내 사용량 행 중 기간 시작일이 {@code periodStarts}에 있는 것. 기능과 기간의 짝은 호출한 쪽이 맞춘다. */
    List<AiUsage> findByPeriodStarts(Long userId, Collection<LocalDate> periodStarts);
}
