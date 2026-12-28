package com.cashnest.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cashnest.ai.code.AiExceptionCode;
import com.cashnest.ai.config.AiLimitProperties;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.ai.service.AiUsageService;
import com.cashnest.ai.service.AiUsageWriter;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.support.ApiTestSupport;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/**
 * AI 사용량 테스트의 공용 기반. 시각을 바꿀 수 있는 Clock을 쓰고, writer와 한도 설정은 spy로 감싼다. 하위 클래스는 모두 같은
 * context를 쓴다. 회원 행은 가입 API로 만들어 커밋된 상태다. 서비스는 한도를 {@code AiLimitProperties.limits()}로 읽어야
 * 한도를 바꾸는 테스트가 동작한다.
 */
@Import(AiTestSupport.MutableClockConfig.class)
abstract class AiTestSupport extends ApiTestSupport {

    protected static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Autowired
    protected AiUsageService aiUsageService;

    @Autowired
    protected MutableClock clock;

    @MockitoSpyBean
    protected AiUsageWriter writerSpy;

    @MockitoSpyBean
    protected AiLimitProperties limitsSpy;

    @BeforeEach
    void resetClock() {
        at("2026-12-27T12:00:00+09:00");
    }

    protected void at(String offsetDateTime) {
        clock.set(OffsetDateTime.parse(offsetDateTime).toInstant());
    }

    protected long newUserId() throws Exception {
        return signupAndGetId(uniqueEmail());
    }

    protected void insertUsage(long userId, AiFeature feature, String periodStart, int usedCount) {
        jdbc.update("INSERT INTO ai_usages (user_id, feature, period_start, used_count, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, '2020-01-01T00:00:00Z', '2020-01-01T00:00:00Z')",
                userId, feature.name(), LocalDate.parse(periodStart), usedCount);
    }

    /** 회원의 모든 사용량 행을 "FEATURE|기간 시작일|사용량" 문자열로 돌려준다. */
    protected java.util.List<String> usageRows(long userId) {
        return jdbc.queryForList("SELECT feature || '|' || period_start || '|' || used_count FROM ai_usages "
                + "WHERE user_id = ? ORDER BY feature, period_start", String.class, userId);
    }

    protected Instant updatedAt(long userId) {
        return jdbc.queryForObject("SELECT updated_at FROM ai_usages WHERE user_id = ?",
                (rs, rowNum) -> rs.getObject(1, OffsetDateTime.class).toInstant(), userId);
    }

    protected static void assertLimitExceeded(ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOfSatisfying(ApplicationException.class,
                e -> assertThat(e.getExceptionCode()).isEqualTo(AiExceptionCode.AI_USAGE_LIMIT_EXCEEDED));
    }

    /** 테스트가 시각을 바꾸는 Asia/Seoul Clock. */
    static final class MutableClock extends Clock {

        private volatile Instant instant = Instant.parse("2026-12-27T03:00:00Z");

        void set(Instant value) {
            this.instant = value;
        }

        @Override
        public ZoneId getZone() {
            return SEOUL;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return Clock.fixed(instant, zone);
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @TestConfiguration
    static class MutableClockConfig {

        @Bean
        @Primary
        MutableClock mutableClock() {
            return new MutableClock();
        }
    }
}
