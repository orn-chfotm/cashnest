package com.cashnest.ai.client;

import java.util.List;

/** 입력을 분석하지 않고 등록된 예시를 돌려주는 모의 구현. */
public class MockAiClient implements AiClient {

    private final List<MockAiExample> examples;

    public MockAiClient(List<MockAiExample> examples) {
        this.examples = List.copyOf(examples);
    }

    @Override
    public <T> T call(AiRequest<T> request) {
        return null; // 골격: 구현 전
    }
}
