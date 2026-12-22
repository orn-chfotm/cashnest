package com.cashnest.global.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.CashnestBackendApplication;
import com.cashnest.TestcontainersConfiguration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * JWT_SECRET이 없거나, 비어 있거나, UTF-8로 32바이트보다 짧으면 애플리케이션은 시작에 실패해야 하고,
 * 실패 메시지가 그 값을 출력해서는 안 된다. 값은 명령줄 인자로 넘기며, 이는 Gradle
 * 시스템 프로퍼티보다 우선한다.
 */
class JwtSecretStartupTest {

    private String originalSecret;

    @BeforeEach
    void rememberSystemProperty() {
        originalSecret = System.getProperty("JWT_SECRET");
    }

    @AfterEach
    void restoreSystemProperty() {
        if (originalSecret == null) {
            System.clearProperty("JWT_SECRET");
        } else {
            System.setProperty("JWT_SECRET", originalSecret);
        }
    }

    /** 시작 실패를 돌려주고, 애플리케이션이 시작됐으면 null을 돌려준다. */
    private static Throwable startWith(String... args) {
        try (ConfigurableApplicationContext ignored = new SpringApplicationBuilder(
                        CashnestBackendApplication.class, TestcontainersConfiguration.class)
                .web(WebApplicationType.NONE)
                .run(args)) {
            return null;
        } catch (RuntimeException e) {
            return e;
        }
    }

    private static String messagesOf(Throwable failure) {
        StringBuilder all = new StringBuilder();
        for (Throwable t = failure; t != null; t = t.getCause()) {
            all.append(t.getMessage()).append('\n');
        }
        return all.toString();
    }

    @Test
    void secretShorterThan32BytesFailsAndSecretOf32BytesStarts() {
        assertThat(startWith("--JWT_SECRET=" + "a".repeat(31))).isNotNull();
        assertThat(startWith("--JWT_SECRET=" + "a".repeat(32))).isNull();
    }

    @Test
    void multiByteSecretIsMeasuredInBytes() {
        // 11자이지만 31바이트
        assertThat(startWith("--JWT_SECRET=" + "가".repeat(10) + "a")).isNotNull();
    }

    @Test
    void emptySecretFailsStartup() {
        assertThat(startWith("--JWT_SECRET=")).isNotNull();
    }

    @Test
    void missingSecretFailsStartup() {
        System.clearProperty("JWT_SECRET");

        assertThat(startWith()).isNotNull();
    }

    @Test
    void startupFailureDoesNotContainTheSecretValue() {
        String shortSecret = "short-secret-value-do-not-leak";

        Throwable failure = startWith("--JWT_SECRET=" + shortSecret);

        assertThat(failure).isNotNull();
        assertThat(messagesOf(failure)).doesNotContain(shortSecret);
    }
}
