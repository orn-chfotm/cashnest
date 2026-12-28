package com.cashnest.ai.client.local;

import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.config.AiProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** {@code cashnest.ai.provider=ollama}일 때 AiClient Bean을 만든다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AiProperties.class)
public class OllamaClientConfig {

    @Bean
    @ConditionalOnProperty(name = "cashnest.ai.provider", havingValue = "ollama")
    public AiClient ollamaClient() {
        // TODO: 테스트 검토 뒤 구현한다
        return new AiClient() {
            @Override
            public <T> T call(AiRequest<T> request) {
                throw new UnsupportedOperationException("Ollama client is not implemented");
            }
        };
    }
}
