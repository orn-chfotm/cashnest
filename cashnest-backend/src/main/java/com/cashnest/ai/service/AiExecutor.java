package com.cashnest.ai.service;

import com.cashnest.ai.client.AiCallException;
import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.code.AiExceptionCode;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.global.error.exception.ApplicationException;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 차감, 작업, 실패 시 취소의 순서를 한 곳에서 처리하는 실행기. */
@Service
@RequiredArgsConstructor
public class AiExecutor {

    private static final Logger log = LoggerFactory.getLogger(AiExecutor.class);

    private final AiUsageService aiUsageService;
    private final AiClient aiClient;

    /**
     * 1회 차감한 뒤 작업을 실행한다. 작업이 정상으로 끝나지 않으면 차감을 취소한다.
     *
     * @throws com.cashnest.global.error.exception.ApplicationException 한도 도달이면
     *     {@code AI_USAGE_LIMIT_EXCEEDED}, AI 호출 실패면 {@code AI_UNAVAILABLE}
     */
    public <T> T execute(Long userId, AiFeature feature, Function<AiClient, T> work) {
        // 차감과 취소가 각각 바로 확정돼야 하고 AI 응답을 기다리는 동안 DB를 잡지 않아야 하므로 트랜잭션을 걸지 않는다
        long startedAt = System.nanoTime();
        AiUsageTicket ticket = consume(userId, feature, startedAt);
        String outcome = "WORK_FAILED";
        boolean completed = false;
        try {
            T result = work.apply(aiClient);
            completed = true;
            outcome = "SUCCESS";
            return result;
        } catch (AiCallException e) {
            outcome = e.failureType().name();
            // 원래 예외에는 응답 원문이 섞일 수 있어 cause로 넘기지 않는다
            throw new ApplicationException(AiExceptionCode.AI_UNAVAILABLE);
        } finally {
            // Error를 포함해 어떤 방식으로 끝나도 결과를 완성하지 못했으면 세지 않는다
            if (!completed) {
                cancelQuietly(ticket);
            }
            logCall(feature, outcome, startedAt);
        }
    }

    /**
     * 이미 예약한 작업의 AI 호출. 차감도 취소도 하지 않고 AI 실패 변환과 로그만 {@link #execute}와 같게 한다. upload만 쓴다.
     *
     * @throws ApplicationException AI 호출 실패면 {@code AI_UNAVAILABLE}
     */
    public <T> T executeReserved(AiFeature feature, Function<AiClient, T> work) {
        long startedAt = System.nanoTime();
        String outcome = "WORK_FAILED";
        try {
            T result = work.apply(aiClient);
            outcome = "SUCCESS";
            return result;
        } catch (AiCallException e) {
            outcome = e.failureType().name();
            // 원래 예외에는 응답 원문이 섞일 수 있어 cause로 넘기지 않는다
            throw new ApplicationException(AiExceptionCode.AI_UNAVAILABLE);
        } finally {
            logCall(feature, outcome, startedAt);
        }
    }

    private AiUsageTicket consume(Long userId, AiFeature feature, long startedAt) {
        try {
            return aiUsageService.consume(userId, feature);
        } catch (ApplicationException e) {
            if (e.getExceptionCode() == AiExceptionCode.AI_USAGE_LIMIT_EXCEEDED) {
                logCall(feature, "LIMIT_EXCEEDED", startedAt);
            }
            throw e;
        }
    }

    private void cancelQuietly(AiUsageTicket ticket) {
        try {
            aiUsageService.cancel(ticket);
        } catch (RuntimeException e) {
            // 원래 오류를 덮지 않는다. 예외 메시지와 stack trace에는 SQL 값이 섞일 수 있어 클래스 이름만 남긴다
            log.error("ai usage cancel failed feature={} exception={}", ticket.feature(),
                    e.getClass().getSimpleName());
        }
    }

    private void logCall(AiFeature feature, String outcome, long startedAt) {
        log.info("ai call feature={} result={} elapsedMs={}", feature, outcome,
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt));
    }
}
