package com.cashnest.ai.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** 기능의 순서·기간 단위와 기간 시작일 계산. */
class AiPeriodTest {

    @Test
    void featuresAreDeclaredInContractOrderWithTheirPeriods() {
        assertThat(AiFeature.values()).containsExactly(AiFeature.UPLOAD_SCAN, AiFeature.REPORT, AiFeature.CHAT);
        assertThat(AiFeature.UPLOAD_SCAN.period()).isEqualTo(AiPeriod.DAY);
        assertThat(AiFeature.REPORT.period()).isEqualTo(AiPeriod.MONTH);
        assertThat(AiFeature.CHAT.period()).isEqualTo(AiPeriod.DAY);
    }

    @Test
    void dayStartsOnTheSameDayAndTheNextOneOnTheFollowingDay() {
        assertThat(AiPeriod.DAY.startOf(LocalDate.of(2026, 12, 31))).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(AiPeriod.DAY.nextStartOf(LocalDate.of(2026, 12, 31))).isEqualTo(LocalDate.of(2027, 1, 1));
    }

    @Test
    void monthStartsOnTheFirstDayAndTheNextOneOnTheFirstDayOfTheFollowingMonth() {
        assertThat(AiPeriod.MONTH.startOf(LocalDate.of(2026, 12, 31))).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(AiPeriod.MONTH.nextStartOf(LocalDate.of(2026, 12, 31))).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(AiPeriod.MONTH.nextStartOf(LocalDate.of(2028, 1, 31))).isEqualTo(LocalDate.of(2028, 2, 1));
    }
}
