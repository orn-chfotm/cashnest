package com.cashnest.global.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.env.PropertiesPropertySourceLoader;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mock.env.MockEnvironment;

/**
 * .env 형식 파일(application-local.yml의
 * spring.config.import: optional:file:.env[.properties]처럼 .properties로 읽음)이 특수문자를 어떻게 전달하는지
 * 확인한다. 이 파일은 가짜 값을 담은 테스트 리소스이며 실제 .env는 읽지 않는다. 전체 Environment에서는 Gradle
 * 시스템 프로퍼티 JWT_SECRET이 우선하므로, 이 테스트들은 로드된 source를 직접 읽는다.
 */
class EnvPropertiesLoadingTest {

    private static final String RESOURCE = "jwt-secret-special.properties";

    private static final String SPECIAL = "!#$%&\"' test-special-secret-0123456789";
    private static final String HASH_START = "#test-hash-start-secret-0123456789-abc";
    private static final String QUOTED_WITH_QUOTES = "\"test-quoted-secret-0123456789-abcdefgh\"";
    private static final String SINGLE_QUOTED_WITH_QUOTES = "'test-single-quoted-secret-0123456789'";

    private static PropertySource<?> load() throws IOException {
        List<PropertySource<?>> sources =
                new PropertiesPropertySourceLoader().load("env-file", new ClassPathResource(RESOURCE));
        assertThat(sources).hasSize(1);
        return sources.get(0);
    }

    private static void assertBytesEqualAndUsableAsJwtSecret(Object loaded, String expected) {
        assertThat(loaded).isNotNull();
        String actual = loaded.toString();
        assertThat(actual.getBytes(StandardCharsets.UTF_8)).isEqualTo(expected.getBytes(StandardCharsets.UTF_8));

        JwtTokenProvider provider = new JwtTokenProvider(actual, Clock.systemUTC());
        assertThat(provider.authenticate(provider.issueAccessToken(1L))).isPresent();
    }

    @Test
    void specialCharactersInTheMiddleOfTheValueSurvive() throws IOException {
        assertBytesEqualAndUsableAsJwtSecret(load().getProperty("JWT_SECRET"), SPECIAL);
    }

    @Test
    void valueStartingWithHashIsNotTreatedAsComment() throws IOException {
        assertBytesEqualAndUsableAsJwtSecret(load().getProperty("JWT_SECRET_HASH_START"), HASH_START);
    }

    @Test
    void quotesAroundTheValueStayInTheValue() throws IOException {
        // 동작을 문서화한다: .properties는 따옴표를 제거하지 않으므로 따옴표가 비밀값의 일부가 된다
        assertBytesEqualAndUsableAsJwtSecret(load().getProperty("JWT_SECRET_QUOTED"), QUOTED_WITH_QUOTES);
        assertBytesEqualAndUsableAsJwtSecret(
                load().getProperty("JWT_SECRET_SINGLE_QUOTED"), SINGLE_QUOTED_WITH_QUOTES);
    }

    @Test
    void placeholderReferenceDoesNotReinterpretDollarOrPercentInTheValue() throws IOException {
        MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(load());
        environment.getPropertySources().addLast(new MapPropertySource(
                "application-yml", java.util.Map.of("cashnest.jwt.secret", "${JWT_SECRET}")));

        assertBytesEqualAndUsableAsJwtSecret(environment.getProperty("cashnest.jwt.secret"), SPECIAL);
    }

    @Test
    void configImportOfThePropertiesFileLoadsTheSameValues() {
        try (ConfigurableApplicationContext context = new SpringApplicationBuilder(EmptyConfig.class)
                .web(WebApplicationType.NONE)
                .run("--spring.config.import=classpath:" + RESOURCE)) {
            PropertySource<?> imported = null;
            for (PropertySource<?> source : context.getEnvironment().getPropertySources()) {
                if (source.getName().contains("jwt-secret-special")) {
                    imported = source;
                }
            }

            assertThat(imported).isNotNull();
            assertBytesEqualAndUsableAsJwtSecret(imported.getProperty("JWT_SECRET"), SPECIAL);
            assertBytesEqualAndUsableAsJwtSecret(imported.getProperty("JWT_SECRET_HASH_START"), HASH_START);
        }
    }

    @Configuration
    static class EmptyConfig {
    }
}
