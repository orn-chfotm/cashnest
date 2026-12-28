package com.cashnest.ai.code;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

/** API 계약 §6의 AI 오류 코드. */
class AiExceptionCodeTest {

    @Test
    void usageLimitExceededMatchesTheContract() {
        AiExceptionCode code = AiExceptionCode.AI_USAGE_LIMIT_EXCEEDED;

        assertThat(code.getHttpStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
        assertThat(code.getCode()).isEqualTo("AI_USAGE_LIMIT_EXCEEDED");
        assertThat(code.getMessage()).isEqualTo("AI 사용 한도를 초과했습니다.");
    }

    @Test
    void unavailableMatchesTheContract() {
        AiExceptionCode code = AiExceptionCode.AI_UNAVAILABLE;

        assertThat(code.getHttpStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(code.getCode()).isEqualTo("AI_UNAVAILABLE");
        assertThat(code.getMessage()).isEqualTo("AI 응답을 받지 못했습니다. 잠시 후 다시 시도해주세요.");
    }
}
