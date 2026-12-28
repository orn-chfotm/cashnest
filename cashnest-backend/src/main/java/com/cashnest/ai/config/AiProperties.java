package com.cashnest.ai.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** AI 구현 선택과 방식별 접속 설정({@code cashnest.ai.*}). 값이 없거나 형식이 틀리면 기동에 실패한다. */
@ConfigurationProperties("cashnest.ai")
public record AiProperties(Provider provider, OpenAi openai, Ollama ollama) {

    public AiProperties {
        if (provider == null) {
            throw new IllegalArgumentException("cashnest.ai.provider 값이 필요합니다.");
        }
        if (openai == null) {
            throw new IllegalArgumentException("cashnest.ai.openai 설정이 필요합니다.");
        }
        if (ollama == null) {
            throw new IllegalArgumentException("cashnest.ai.ollama 설정이 필요합니다.");
        }
    }

    /** AI 구현의 종류. */
    public enum Provider {
        MOCK,
        OPENAI,
        OLLAMA
    }

    /** 로컬 LLM(Ollama) 접속 설정. 주소 검사는 provider가 {@code ollama}일 때만 하므로 여기서 하지 않는다. */
    public record Ollama(String baseUrl, String textModel, String visionModel, Double temperature, Duration timeout) {

        public Ollama {
            requireModelSettings("cashnest.ai.ollama.", baseUrl, textModel, visionModel, temperature, timeout);
        }
    }

    /** OpenAI 접속 설정. 모의 구현은 키 없이 기동해야 하므로 {@code apiKey}는 여기서 검사하지 않는다. */
    public record OpenAi(String apiKey, String baseUrl, String textModel, String visionModel, Double temperature,
                         Duration timeout) {

        public OpenAi {
            requireModelSettings("cashnest.ai.openai.", baseUrl, textModel, visionModel, temperature, timeout);
        }

        // record 기본 toString은 키를 그대로 드러낸다
        @Override
        public String toString() {
            return "OpenAi[baseUrl=" + baseUrl + ", textModel=" + textModel + ", visionModel=" + visionModel
                    + ", temperature=" + temperature + ", timeout=" + timeout + "]";
        }
    }

    private static void requireModelSettings(String prefix, String baseUrl, String textModel, String visionModel,
                                             Double temperature, Duration timeout) {
        requireText(baseUrl, prefix + "base-url");
        requireText(textModel, prefix + "text-model");
        requireText(visionModel, prefix + "vision-model");
        if (temperature == null) {
            throw new IllegalArgumentException(prefix + "temperature 값이 필요합니다.");
        }
        if (timeout == null || !timeout.isPositive()) {
            throw new IllegalArgumentException(prefix + "timeout 값은 0보다 커야 합니다.");
        }
    }

    private static void requireText(String value, String name) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(name + " 값이 필요합니다.");
        }
    }
}
