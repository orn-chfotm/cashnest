package com.cashnest.ai.client.mock;

import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.config.AiProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** {@code cashnest.ai.provider=mock}일 때 AiClient Bean을 만든다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AiProperties.class)
public class MockAiClientConfig {

    @Bean
    @ConditionalOnProperty(name = "cashnest.ai.provider", havingValue = "mock")
    public AiClient mockAiClient(ObjectProvider<MockAiExample> examples) {
        return new MockAiClient(examples.orderedStream().toList());
    }
}
