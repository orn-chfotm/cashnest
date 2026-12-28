package com.cashnest.ai.config;

import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.MockAiClient;
import com.cashnest.ai.client.MockAiExample;
import com.cashnest.ai.client.OpenAiClient;
import java.io.IOException;
import okhttp3.Interceptor;
import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okio.BufferedSink;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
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
    public OpenAiChatModel openAiChatModel(AiProperties properties) {
        AiProperties.OpenAi openAi = properties.openai();
        // 라이브러리는 빈 키를 인증 없는 호출로 받아들여 기동하므로 여기서 거부한다
        if (openAi.apiKey() == null || openAi.apiKey().isBlank()) {
            throw new IllegalStateException(
                    "cashnest.ai.openai.api-key 값이 필요합니다. 환경 변수 OPENAI_API_KEY를 설정하세요.");
        }
        return OpenAiChatModel.builder()
                .options(options(openAi))
                .httpClientBuilderCustomizer(builder -> builder.interceptor(AiClientConfig::sendOnce))
                .build();
    }

    @Bean
    @ConditionalOnProperty(name = "cashnest.ai.provider", havingValue = "openai")
    public AiClient openAiClient(OpenAiChatModel chatModel, AiProperties properties) {
        AiProperties.OpenAi openAi = properties.openai();
        return new OpenAiClient(chatModel, options(openAi), openAi.textModel(), openAi.visionModel());
    }

    // apiKey와 baseUrl을 비워 두면 SDK가 환경 변수를 직접 읽으므로 항상 설정값을 넣는다
    private static OpenAiChatOptions options(AiProperties.OpenAi openAi) {
        return OpenAiChatOptions.builder()
                .baseUrl(openAi.baseUrl())
                .apiKey(openAi.apiKey())
                .model(openAi.textModel())
                .temperature(openAi.temperature())
                .timeout(openAi.timeout())
                .maxRetries(0)
                .build();
    }

    // maxRetries(0)은 SDK의 재시도만 끈다. OkHttp는 408·503·307·308 응답과 연결 오류에서 요청을 다시 보내므로
    // 본문을 한 번만 보낼 수 있다고 표시해 막는다
    private static Response sendOnce(Interceptor.Chain chain) throws IOException {
        Request request = chain.request();
        RequestBody body = request.body();
        if (body == null) {
            return chain.proceed(request);
        }
        return chain.proceed(request.newBuilder().method(request.method(), oneShot(body)).build());
    }

    private static RequestBody oneShot(RequestBody body) {
        return new RequestBody() {
            @Override
            public MediaType contentType() {
                return body.contentType();
            }

            @Override
            public long contentLength() throws IOException {
                return body.contentLength();
            }

            @Override
            public boolean isOneShot() {
                return true;
            }

            @Override
            public void writeTo(BufferedSink sink) throws IOException {
                body.writeTo(sink);
            }
        };
    }
}
