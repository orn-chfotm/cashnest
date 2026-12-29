package com.cashnest.ai.client.local;

import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.openaicompat.OpenAiCompatibleClient;
import com.cashnest.ai.client.openaicompat.OpenAiCompatibleSettings;
import com.cashnest.ai.config.AiProperties;
import java.net.Proxy;
import java.net.URI;
import java.net.URISyntaxException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** {@code cashnest.ai.provider=ollama}일 때 AiClient Bean을 만든다. */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AiProperties.class)
public class OllamaClientConfig {

    // Ollama는 키를 검사하지 않는다. 비워 두면 SDK가 환경 변수의 실제 OpenAI 키를 읽어 보내므로 자리표시 값을 넣는다
    private static final String PLACEHOLDER_API_KEY = "ollama";

    // 생각하기를 끄지 않으면 CPU에서는 응답이 제한 시간 안에 끝나지 않는다
    private static final String REASONING_EFFORT = "none";

    @Bean
    @ConditionalOnProperty(name = "cashnest.ai.provider", havingValue = "ollama")
    public AiClient ollamaClient(AiProperties properties) {
        AiProperties.Ollama ollama = properties.ollama();
        // 프롬프트와 이미지가 이 컴퓨터 밖으로 나가지 않게 한다
        if (!isLocalAddress(ollama.baseUrl())) {
            // 주소에 인증 정보가 섞였을 수 있어 입력값은 메시지에 넣지 않는다
            throw new IllegalStateException("cashnest.ai.ollama.base-url 값은 이 컴퓨터의 http·https 주소"
                    + "(127.0.0.1, localhost, [::1])여야 합니다.");
        }
        // JVM HTTP 프록시 설정이 있어도 요청이 이 컴퓨터 밖으로 나가지 않게 HTTP 프록시를 쓰지 않는다
        return new OpenAiCompatibleClient(new OpenAiCompatibleSettings(ollama.baseUrl(), PLACEHOLDER_API_KEY,
                ollama.textModel(), ollama.visionModel(), ollama.temperature(), ollama.timeout(), REASONING_EFFORT,
                Proxy.NO_PROXY));
    }

    private static boolean isLocalAddress(String baseUrl) {
        URI uri;
        try {
            uri = new URI(baseUrl);
        } catch (URISyntaxException e) {
            return false;
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                && ("127.0.0.1".equals(host) || "localhost".equalsIgnoreCase(host) || "[::1]".equals(host));
    }
}
