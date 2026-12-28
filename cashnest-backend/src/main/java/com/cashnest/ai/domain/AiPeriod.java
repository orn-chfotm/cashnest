package com.cashnest.ai.domain;

import java.time.LocalDate;

/** AI 사용량을 세는 기간 단위. */
public enum AiPeriod {

    DAY,
    MONTH;

    /** 그 날짜가 속한 기간의 첫날. */
    public LocalDate startOf(LocalDate date) {
        return this == MONTH ? date.withDayOfMonth(1) : date;
    }

    /** 그 날짜가 속한 기간의 다음 기간이 시작하는 날. */
    public LocalDate nextStartOf(LocalDate date) {
        return this == MONTH ? startOf(date).plusMonths(1) : date.plusDays(1);
    }
}
