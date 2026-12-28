package com.cashnest.ai.service;

import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.domain.AiFeature;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;

/** 차감, 작업, 실패 시 취소의 순서를 한 곳에서 처리하는 실행기. */
@RequiredArgsConstructor
public class AiExecutor {

    private final AiUsageService aiUsageService;
    private final AiClient aiClient;

    /**
     * 1회 차감한 뒤 작업을 실행한다. 작업이 정상으로 끝나지 않으면 차감을 취소한다.
     *
     * @throws com.cashnest.global.error.exception.ApplicationException 한도 도달이면
     *     {@code AI_USAGE_LIMIT_EXCEEDED}, AI 호출 실패면 {@code AI_UNAVAILABLE}
     */
    public <T> T execute(Long userId, AiFeature feature, Function<AiClient, T> work) {
        return null; // 골격: 구현 전
    }
}
