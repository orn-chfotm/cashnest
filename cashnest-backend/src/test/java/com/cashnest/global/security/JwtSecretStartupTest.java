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
 * The application must fail to start when JWT_SECRET is missing, empty, or shorter than 32 UTF-8 bytes, and the
 * failure must not print the value. The value is passed as a command line argument, which wins over the Gradle
 * system property.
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

    /** Returns the startup failure, or null when the application started. */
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
        // 11 characters but 31 bytes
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
