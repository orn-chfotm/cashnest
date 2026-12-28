package com.cashnest.ai.client.mock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cashnest.ai.client.AiCallException;
import com.cashnest.ai.client.AiFailureType;
import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.domain.AiFeature;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 모의 구현: 입력을 분석하지 않고 등록된 예시를 돌려준다. */
class MockAiClientTest {

    private record ReportExample(String summary) {
    }

    private static final ReportExample EXAMPLE = new ReportExample("고정 예시");

    private static MockAiExample example(AiFeature feature, Object result) {
        return new MockAiExample() {
            @Override
            public AiFeature feature() {
                return feature;
            }

            @Override
            public Object result() {
                return result;
            }
        };
    }

    private static <T> AiRequest<T> request(AiFeature feature, String userText, Class<T> resultType) {
        return new AiRequest<>(feature, "system", userText, List.of(), resultType);
    }

    private final MockAiClient client = new MockAiClient(List.of(example(AiFeature.REPORT, EXAMPLE)));

    private static void assertEmpty(Runnable call) {
        assertThatThrownBy(call::run).isInstanceOfSatisfying(AiCallException.class,
                e -> assertThat(e.failureType()).isEqualTo(AiFailureType.EMPTY));
    }

    @Test
    void returnsTheRegisteredExample() {
        assertThat(client.call(request(AiFeature.REPORT, "a", ReportExample.class))).isSameAs(EXAMPLE);
    }

    @Test
    void returnsTheSameValueForDifferentInput() {
        ReportExample first = client.call(request(AiFeature.REPORT, "첫 번째 입력", ReportExample.class));
        ReportExample second = client.call(request(AiFeature.REPORT, "다른 입력", ReportExample.class));

        assertThat(first).isEqualTo(new ReportExample("고정 예시"));
        assertThat(second).isEqualTo(new ReportExample("고정 예시"));
    }

    @Test
    void picksTheExampleMatchingTheResultType() {
        MockAiClient two = new MockAiClient(
                List.of(example(AiFeature.REPORT, "text example"), example(AiFeature.REPORT, EXAMPLE)));

        assertThat(two.call(request(AiFeature.REPORT, "a", ReportExample.class))).isSameAs(EXAMPLE);
    }

    @Test
    void unregisteredFeatureIsEmpty() {
        assertEmpty(() -> client.call(request(AiFeature.CHAT, "a", ReportExample.class)));
    }

    @Test
    void differentResultTypeIsEmpty() {
        assertEmpty(() -> client.call(request(AiFeature.REPORT, "a", String.class)));
    }
}
