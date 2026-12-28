package com.cashnest.ai.client.mock;

import com.cashnest.ai.client.AiCallException;
import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.AiFailureType;
import com.cashnest.ai.client.AiRequest;
import java.util.List;

/** 입력을 분석하지 않고 등록된 예시를 돌려주는 모의 구현. */
public class MockAiClient implements AiClient {

    private final List<MockAiExample> examples;

    public MockAiClient(List<MockAiExample> examples) {
        this.examples = List.copyOf(examples);
    }

    @Override
    public <T> T call(AiRequest<T> request) {
        // 한 기능이 결과 타입이 다른 호출을 여러 번 할 수 있어 타입까지 맞는 예시를 고른다
        return examples.stream()
                .filter(example -> example.feature() == request.feature())
                .map(MockAiExample::result)
                .filter(request.resultType()::isInstance)
                .map(request.resultType()::cast)
                .findFirst()
                .orElseThrow(() -> new AiCallException(AiFailureType.EMPTY));
    }
}
