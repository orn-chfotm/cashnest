package com.cashnest.ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.client.api.OpenAiClientConfig;
import com.cashnest.ai.client.local.OllamaClientConfig;
import com.cashnest.ai.client.mock.MockAiClient;
import com.cashnest.ai.client.mock.MockAiClientConfig;
import com.cashnest.ai.client.mock.MockAiExample;
import com.cashnest.ai.client.openaicompat.OpenAiCompatibleClient;
import com.cashnest.ai.client.openaicompat.OpenAiCompatibleSettings;
import com.cashnest.ai.domain.AiFeature;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

/** cashnest.ai.provider에 따른 구현 전환과 설정 검증. DB 없이 설정 Bean만 띄운다. */
class AiClientConfigTest {

    private static final String KEY = "sk-test-FAKE-KEY-9d1c";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withUserConfiguration(OpenAiClientConfig.class, OllamaClientConfig.class, MockAiClientConfig.class);

    private ApplicationContextRunner openAi() {
        return runner.withPropertyValues("cashnest.ai.provider=openai", "cashnest.ai.openai.api-key=" + KEY);
    }

    private ApplicationContextRunner ollama() {
        return runner.withPropertyValues("cashnest.ai.provider=ollama");
    }

    /** 아무것도 열려 있지 않은 임시 포트의 주소. */
    private static String unusedLocalUrl() {
        try (ServerSocket socket = new ServerSocket(0, 0, InetAddress.getLoopbackAddress())) {
            return "http://127.0.0.1:" + socket.getLocalPort() + "/v1";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 앞뒤 공백까지 그대로 넣어야 하는 값을 가장 높은 우선순위로 둔다. */
    private static ApplicationContextRunner withRawProperty(ApplicationContextRunner target, String name,
                                                            String value) {
        return target.withInitializer(context -> context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("raw " + name, Map.of(name, value))));
    }

    private static String stackTraceOf(Throwable error) {
        StringWriter writer = new StringWriter();
        error.printStackTrace(new PrintWriter(writer));
        return writer.toString();
    }

    private static void assertStartupFails(ApplicationContextRunner target, String expectedText) {
        target.run(context -> {
            assertThat(context).hasFailed();
            assertThat(stackTraceOf(context.getStartupFailure())).contains(expectedText).doesNotContain(KEY);
        });
    }

    private static void assertSingleClient(ApplicationContextRunner target, Class<? extends AiClient> type) {
        target.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context.getBeansOfType(AiClient.class).values()).singleElement().isExactlyInstanceOf(type);
        });
    }

    private static Object yamlValue(String file, String name) throws IOException {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader().load(file, new ClassPathResource(file));
        return sources.stream()
                .map(source -> source.getProperty(name))
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    @Test
    void defaultConfigurationUsesTheMockClient() {
        assertSingleClient(runner, MockAiClient.class);
    }

    @Test
    void registeredExampleBeanReachesTheMockClient() {
        runner.withBean(MockAiExample.class, () -> new MockAiExample() {
            @Override
            public AiFeature feature() {
                return AiFeature.CHAT;
            }

            @Override
            public Object result() {
                return "example";
            }
        }).run(context -> assertThat(context.getBean(AiClient.class)
                .call(new AiRequest<>(AiFeature.CHAT, "s", "u", List.of(), String.class)))
                .isEqualTo("example"));
    }

    @Test
    void openAiProviderUsesTheOpenAiClient() {
        assertSingleClient(openAi(), OpenAiCompatibleClient.class);
    }

    @Test
    void ollamaProviderUsesTheOpenAiCompatibleClient() {
        assertSingleClient(ollama(), OpenAiCompatibleClient.class);
    }

    @Test
    void ollamaStartsWithoutKeyOrServer() {
        assertSingleClient(withRawProperty(
                ollama().withPropertyValues("cashnest.ai.ollama.base-url=" + unusedLocalUrl()),
                "cashnest.ai.openai.api-key", ""), OpenAiCompatibleClient.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://192.168.0.10:11434/v1", "https://api.openai.com/v1"})
    void ollamaAddressIsNotCheckedForOtherProviders(String url) {
        String property = "cashnest.ai.ollama.base-url=" + url;

        assertSingleClient(runner.withPropertyValues("cashnest.ai.provider=mock", property), MockAiClient.class);
        assertSingleClient(openAi().withPropertyValues(property), OpenAiCompatibleClient.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "http://127.0.0.1:11434/v1",
        "http://localhost:11434/v1",
        "http://LOCALHOST:11434/v1",
        "http://[::1]:11434/v1"
    })
    void ollamaAllowsTheLocalAddress(String url) {
        assertSingleClient(ollama().withPropertyValues("cashnest.ai.ollama.base-url=" + url),
                OpenAiCompatibleClient.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "http://127.0.0.1.evil.com/v1",
        "http://127.0.0.1@evil.com/v1",
        "http://localhost.evil.com/v1",
        "http://evil.com/127.0.0.1",
        "http://evil.com/?h=localhost",
        "http://192.168.0.10:11434/v1",
        "http://0.0.0.0:11434/v1",
        "https://api.openai.com/v1",
        "127.0.0.1:11434/v1",
        "file://localhost/v1"
    })
    void ollamaRejectsANonLocalAddress(String url) {
        assertStartupFails(ollama().withPropertyValues("cashnest.ai.ollama.base-url=" + url),
                "cashnest.ai.ollama.base-url");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "cashnest.ai.ollama.base-url=",
        "cashnest.ai.ollama.text-model=",
        "cashnest.ai.ollama.vision-model=",
        "cashnest.ai.ollama.timeout=0s",
        "cashnest.ai.ollama.timeout=-1s",
        "cashnest.ai.ollama.timeout=abc"
    })
    void invalidOllamaSettingFailsStartup(String property) {
        assertStartupFails(ollama().withPropertyValues(property), "cashnest.ai.ollama");
    }

    /** 설정 누락을 만들 때 쓰는 정상 값 전체. {@code application.yml}의 기본값이 채워지지 않게 직접 준다. */
    private static final List<String> REQUIRED_SETTINGS = List.of(
            "cashnest.ai.provider=mock",
            "cashnest.ai.openai.base-url=http://127.0.0.1:1/v1",
            "cashnest.ai.openai.text-model=text",
            "cashnest.ai.openai.vision-model=vision",
            "cashnest.ai.openai.temperature=0.2",
            "cashnest.ai.openai.timeout=1s",
            "cashnest.ai.ollama.base-url=http://127.0.0.1:1/v1",
            "cashnest.ai.ollama.text-model=text",
            "cashnest.ai.ollama.vision-model=vision",
            "cashnest.ai.ollama.temperature=0.2",
            "cashnest.ai.ollama.timeout=1s");

    /** {@code application.yml}을 읽지 않고, 이름이 {@code omitted}로 시작하는 값만 뺀 설정. */
    private static ApplicationContextRunner withoutYaml(String omitted) {
        return new ApplicationContextRunner()
                .withUserConfiguration(OpenAiClientConfig.class, OllamaClientConfig.class, MockAiClientConfig.class)
                .withPropertyValues(REQUIRED_SETTINGS.stream()
                        .filter(property -> !property.startsWith(omitted))
                        .toArray(String[]::new));
    }

    // 아래 누락 테스트가 빠진 값 때문에만 실패한다는 대조군
    @Test
    void startsWithOnlyTheRequiredSettings() {
        assertSingleClient(withoutYaml("nothing-is-omitted"), MockAiClient.class);
    }

    @ParameterizedTest
    @CsvSource({
        "cashnest.ai.openai., cashnest.ai.openai 설정이 필요합니다.",
        "cashnest.ai.ollama., cashnest.ai.ollama 설정이 필요합니다.",
        "cashnest.ai.openai.temperature, cashnest.ai.openai.temperature 값이 필요합니다.",
        "cashnest.ai.ollama.temperature, cashnest.ai.ollama.temperature 값이 필요합니다."
    })
    void missingSettingFailsStartup(String omitted, String expectedText) {
        assertStartupFails(withoutYaml(omitted), expectedText);
    }

    @Test
    void compatibleSettingsToStringDoesNotExposeTheKey() {
        OpenAiCompatibleSettings settings = new OpenAiCompatibleSettings("http://127.0.0.1:1/v1", KEY, "text",
                "vision", 0.2, Duration.ofSeconds(1), null, null);

        assertThat(settings.toString()).doesNotContain(KEY);
    }

    @Test
    void unknownProviderFailsStartup() {
        assertStartupFails(runner.withPropertyValues("cashnest.ai.provider=other"), "cashnest.ai");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   "})
    void openAiWithoutKeyFailsStartup(String key) {
        assertStartupFails(withRawProperty(runner.withPropertyValues("cashnest.ai.provider=openai"),
                "cashnest.ai.openai.api-key", key), "cashnest.ai.openai.api-key");
    }

    @Test
    void mockStartsWithoutKey() {
        assertSingleClient(withRawProperty(runner.withPropertyValues("cashnest.ai.provider=mock"),
                "cashnest.ai.openai.api-key", ""), MockAiClient.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "cashnest.ai.openai.base-url=",
        "cashnest.ai.openai.text-model=",
        "cashnest.ai.openai.vision-model=",
        "cashnest.ai.openai.timeout=0s",
        "cashnest.ai.openai.timeout=-1s",
        "cashnest.ai.openai.timeout=abc"
    })
    void invalidOpenAiSettingFailsStartupWithoutExposingTheKey(String property) {
        assertStartupFails(openAi().withPropertyValues(property), "cashnest.ai");
    }

    @Test
    void propertiesToStringDoesNotExposeTheKey() {
        openAi().run(context -> {
            AiProperties properties = context.getBean(AiProperties.class);
            assertThat(properties.openai().apiKey()).isEqualTo(KEY);
            assertThat(properties.toString()).doesNotContain(KEY);
            assertThat(properties.openai().toString()).doesNotContain(KEY);
        });
    }

    @Test
    void applicationYmlHasTheDocumentedDefaults() throws IOException {
        String file = "application.yml";

        assertThat(yamlValue(file, "cashnest.ai.provider")).isEqualTo("mock");
        assertThat(yamlValue(file, "cashnest.ai.openai.api-key")).isEqualTo("${OPENAI_API_KEY:}");
        assertThat(yamlValue(file, "cashnest.ai.openai.base-url")).isEqualTo("https://api.openai.com/v1");
        assertThat(yamlValue(file, "cashnest.ai.openai.text-model")).isEqualTo("gpt-4o-mini");
        assertThat(yamlValue(file, "cashnest.ai.openai.vision-model")).isEqualTo("gpt-4o-mini");
        assertThat(yamlValue(file, "cashnest.ai.openai.temperature")).isEqualTo(0.2);
        assertThat(yamlValue(file, "cashnest.ai.openai.timeout")).isEqualTo("30s");
    }

    @Test
    void applicationYmlHasTheDocumentedOllamaDefaults() throws IOException {
        String file = "application.yml";

        assertThat(yamlValue(file, "cashnest.ai.ollama.base-url")).isEqualTo("http://127.0.0.1:11434/v1");
        assertThat(yamlValue(file, "cashnest.ai.ollama.text-model")).isEqualTo("qwen3.5:4b");
        assertThat(yamlValue(file, "cashnest.ai.ollama.vision-model")).isEqualTo("qwen3.5:4b");
        assertThat(yamlValue(file, "cashnest.ai.ollama.temperature")).isEqualTo(0.2);
        assertThat(yamlValue(file, "cashnest.ai.ollama.timeout")).isEqualTo("5m");
    }

    @Test
    void prodProfileUsesOpenAi() throws IOException {
        assertThat(yamlValue("application-prod.yml", "cashnest.ai.provider")).isEqualTo("openai");
    }

    @Test
    void localProfileDoesNotSetTheProvider() throws IOException {
        assertThat(yamlValue("application-local.yml", "cashnest.ai.provider")).isNull();
    }
}
