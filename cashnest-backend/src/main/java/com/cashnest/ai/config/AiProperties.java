package com.cashnest.ai.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** AI 구현 선택과 OpenAI 접속 설정({@code cashnest.ai.*}). 값이 없거나 형식이 틀리면 기동에 실패한다. */
@ConfigurationProperties("cashnest.ai")
public record AiProperties(Provider provider, OpenAi openai) {

    public AiProperties {
        if (provider == null) {
            throw new IllegalArgumentException("cashnest.ai.provider 값이 필요합니다.");
        }
        if (openai == null) {
            throw new IllegalArgumentException("cashnest.ai.openai 설정이 필요합니다.");
        }
    }

    /** AI 구현의 종류. */
    public enum Provider {
        MOCK,
        OPENAI
    }

    /** OpenAI 접속 설정. 모의 구현은 키 없이 기동해야 하므로 {@code apiKey}는 여기서 검사하지 않는다. */
    public record OpenAi(String apiKey, String baseUrl, String textModel, String visionModel, Double temperature,
                         Duration timeout) {

        public OpenAi {
            requireText(baseUrl, "base-url");
            requireText(textModel, "text-model");
            requireText(visionModel, "vision-model");
            if (temperature == null) {
                throw new IllegalArgumentException("cashnest.ai.openai.temperature 값이 필요합니다.");
            }
            if (timeout == null || !timeout.isPositive()) {
                throw new IllegalArgumentException("cashnest.ai.openai.timeout 값은 0보다 커야 합니다.");
            }
        }

        private static void requireText(String value, String name) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException("cashnest.ai.openai." + name + " 값이 필요합니다.");
            }
        }

        // record 기본 toString은 키를 그대로 드러낸다
        @Override
        public String toString() {
            return "OpenAi[baseUrl=" + baseUrl + ", textModel=" + textModel + ", visionModel=" + visionModel
                    + ", temperature=" + temperature + ", timeout=" + timeout + "]";
        }
    }
}
