package com.cashnest.ai.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** AI 구현 선택과 OpenAI 접속 설정({@code cashnest.ai.*}). */
@ConfigurationProperties("cashnest.ai")
public record AiProperties(Provider provider, OpenAi openai) {

    /** AI 구현의 종류. */
    public enum Provider {
        MOCK,
        OPENAI
    }

    /** OpenAI 접속 설정. */
    public record OpenAi(String apiKey, String baseUrl, String textModel, String visionModel, Double temperature,
                         Duration timeout) {
    }
}
