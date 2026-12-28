package com.cashnest.ai.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import com.cashnest.ai.domain.AiFeature;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

/** cashnest.ai.limits 바인딩과 기동 검증. DB 없이 설정 Bean만 띄운다. */
class AiLimitPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner().withUserConfiguration(Config.class);

    private ApplicationContextRunner withLimits(String uploadScan, String report, String chat) {
        return runner.withPropertyValues(
                "cashnest.ai.limits.upload-scan=" + uploadScan,
                "cashnest.ai.limits.report=" + report,
                "cashnest.ai.limits.chat=" + chat);
    }

    private static void assertStartupFails(ApplicationContextRunner target) {
        target.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasStackTraceContaining("cashnest.ai");
        });
    }

    @Test
    void kebabCaseKeysBindToTheFeatureEnum() {
        withLimits("7", "8", "9").run(context -> assertThat(context.getBean(AiLimitProperties.class).limits())
                .containsOnly(entry(AiFeature.UPLOAD_SCAN, 7), entry(AiFeature.REPORT, 8), entry(AiFeature.CHAT, 9)));
    }

    @Test
    void applicationYmlDefaultsAreTwentyFiveAndThirty() {
        runner.withInitializer(new ConfigDataApplicationContextInitializer())
                .run(context -> assertThat(context.getBean(AiLimitProperties.class).limits())
                        .containsOnly(entry(AiFeature.UPLOAD_SCAN, 20), entry(AiFeature.REPORT, 5),
                                entry(AiFeature.CHAT, 30)));
    }

    @Test
    void zeroIsAllowed() {
        withLimits("0", "0", "0").run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void negativeLimitFailsStartup() {
        assertStartupFails(withLimits("20", "-1", "30"));
    }

    @Test
    void missingFeatureFailsStartup() {
        assertStartupFails(runner.withPropertyValues(
                "cashnest.ai.limits.upload-scan=20", "cashnest.ai.limits.report=5"));
    }

    @Test
    void missingLimitsBlockFailsStartup() {
        assertStartupFails(runner);
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(AiLimitProperties.class)
    static class Config {
    }
}
