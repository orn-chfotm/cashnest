package com.cashnest.ai.client.api;

import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.openaicompat.OpenAiCompatibleClient;
import com.cashnest.ai.client.openaicompat.OpenAiCompatibleSettings;
import com.cashnest.ai.config.AiProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** {@code cashnest.ai.provider=openai}일 때 AiClient Bean을 만든다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AiProperties.class)
public class OpenAiClientConfig {

    @Bean
    @ConditionalOnProperty(name = "cashnest.ai.provider", havingValue = "openai")
    public AiClient openAiClient(AiProperties properties) {
        AiProperties.OpenAi openAi = properties.openai();
        // 라이브러리는 빈 키를 인증 없는 호출로 받아들여 기동하므로 여기서 거부한다
        if (openAi.apiKey() == null || openAi.apiKey().isBlank()) {
            throw new IllegalStateException(
                    "cashnest.ai.openai.api-key 값이 필요합니다. 환경 변수 OPENAI_API_KEY를 설정하세요.");
        }
        return new OpenAiCompatibleClient(new OpenAiCompatibleSettings(openAi.baseUrl(), openAi.apiKey(),
                openAi.textModel(), openAi.visionModel(), openAi.temperature(), openAi.timeout(), null, null));
    }
}
