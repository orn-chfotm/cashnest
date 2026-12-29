package com.cashnest.ai.service;

import com.cashnest.ai.code.AiExceptionCode;
import com.cashnest.ai.config.AiLimitProperties;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.domain.AiUsage;
import com.cashnest.ai.dto.AiUsageResponse;
import com.cashnest.ai.dto.AiUsagesResponse;
import com.cashnest.ai.repository.AiUsageQueryRepository;
import com.cashnest.global.error.exception.ApplicationException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** AI 사용량의 차감, 취소, 조회. */
@Service
@RequiredArgsConstructor
public class AiUsageService {

    private static final String UNIQUE_PERIOD = "uk_ai_usages_user_id_feature_period_start";

    private final AiUsageWriter aiUsageWriter;
    private final AiUsageQueryRepository aiUsageQueryRepository;
    private final AiLimitProperties aiLimitProperties;
    private final Clock clock;

    /**
     * 이번 기간 사용량을 1회 차감한다. 차감은 바깥 트랜잭션과 관계없이 바로 확정된다.
     *
     * @return 취소할 때 넘기는 차감 정보
     * @throws ApplicationException {@code AI_USAGE_LIMIT_EXCEEDED}: 이번 기간 사용량이 한도에 닿았을 때
     */
    public AiUsageTicket consume(Long userId, AiFeature feature) {
        // 단계마다 트랜잭션이 따로여야 하므로 이 메서드에는 트랜잭션을 걸지 않는다
        LocalDate periodStart = feature.period().startOf(LocalDate.now(clock));
        int limit = aiLimitProperties.limits().get(feature);
        if (limit <= 0 || !charge(userId, feature, periodStart, limit)) {
            throw new ApplicationException(AiExceptionCode.AI_USAGE_LIMIT_EXCEEDED);
        }
        return new AiUsageTicket(userId, feature, periodStart);
    }

    /** 차감 한 건을 차감한 기간의 행에서 취소한다. 바깥 트랜잭션과 관계없이 바로 확정된다. */
    public void cancel(AiUsageTicket ticket) {
        aiUsageWriter.decrement(ticket);
    }

    /**
     * 바깥 트랜잭션과 함께 확정되는 취소. 트랜잭션 밖에서 부르면 예외다. upload만 쓴다. 영속성 컨텍스트를 비운다.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void cancelInCurrentTransaction(AiUsageTicket ticket) {
        aiUsageQueryRepository.decrementAboveZero(ticket.userId(), ticket.feature(), ticket.periodStart());
    }

    /** 내 기능별 이번 기간 사용량을 {@link AiFeature} 선언 순서로 돌려준다. 기록이 없는 기능의 사용량은 0이다. */
    @Transactional(readOnly = true)
    public AiUsagesResponse getUsages(Long userId) {
        LocalDate today = LocalDate.now(clock);
        Set<LocalDate> periodStarts = Arrays.stream(AiFeature.values())
                .map(feature -> feature.period().startOf(today))
                .collect(Collectors.toSet());
        List<AiUsage> usages = aiUsageQueryRepository.findByPeriodStarts(userId, periodStarts);
        return new AiUsagesResponse(Arrays.stream(AiFeature.values())
                .map(feature -> toResponse(feature, today, usages))
                .toList());
    }

    private boolean charge(Long userId, AiFeature feature, LocalDate periodStart, int limit) {
        if (aiUsageWriter.increment(userId, feature, periodStart, limit)) {
            return true;
        }
        if (aiUsageQueryRepository.exists(userId, feature, periodStart)) {
            // 증가와 조회 사이에 다른 요청이 행을 만들었을 수 있어 한 번 더 시도한다
            return aiUsageWriter.increment(userId, feature, periodStart, limit);
        }
        try {
            aiUsageWriter.insertFirst(userId, feature, periodStart);
            return true;
        } catch (DataIntegrityViolationException e) {
            if (!isViolationOfUniquePeriod(e)) {
                throw e;
            }
            return aiUsageWriter.increment(userId, feature, periodStart, limit);
        }
    }

    private AiUsageResponse toResponse(AiFeature feature, LocalDate today, List<AiUsage> usages) {
        LocalDate periodStart = feature.period().startOf(today);
        int used = usages.stream()
                .filter(usage -> usage.getFeature() == feature && usage.getPeriodStart().equals(periodStart))
                .mapToInt(AiUsage::getUsedCount)
                .findFirst()
                .orElse(0);
        int limit = aiLimitProperties.limits().get(feature);
        return new AiUsageResponse(feature, feature.period(), limit, used, Math.max(limit - used, 0),
                feature.period().nextStartOf(today).atStartOfDay(clock.getZone()).toInstant());
    }

    private boolean isViolationOfUniquePeriod(Throwable error) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve
                    && UNIQUE_PERIOD.equalsIgnoreCase(cve.getConstraintName())) {
                return true;
            }
        }
        return false;
    }
}
