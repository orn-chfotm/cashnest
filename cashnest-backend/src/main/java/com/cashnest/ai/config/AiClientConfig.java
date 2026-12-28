package com.cashnest.ai.config;

import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.MockAiClient;
import com.cashnest.ai.client.MockAiExample;
import com.cashnest.ai.client.OpenAiClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 설정({@code cashnest.ai.provider})에 따라 AiClient Bean 하나를 만든다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AiProperties.class)
public class AiClientConfig {

    @Bean
    @ConditionalOnProperty(name = "cashnest.ai.provider", havingValue = "mock")
    public AiClient mockAiClient(ObjectProvider<MockAiExample> examples) {
        return new MockAiClient(examples.orderedStream().toList());
    }

    @Bean
    @ConditionalOnProperty(name = "cashnest.ai.provider", havingValue = "openai")
    public AiClient openAiClient() {
        return new OpenAiClient();
    }
}
