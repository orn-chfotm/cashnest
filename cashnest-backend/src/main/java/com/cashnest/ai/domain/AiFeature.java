package com.cashnest.ai.domain;

/** AI를 쓰는 기능. 선언 순서가 조회 API의 항목 순서다. */
public enum AiFeature {

    UPLOAD_SCAN(AiPeriod.DAY),
    REPORT(AiPeriod.MONTH),
    CHAT(AiPeriod.DAY);

    private final AiPeriod period;

    AiFeature(AiPeriod period) {
        this.period = period;
    }

    /** 이 기능의 사용량을 세는 기간 단위. */
    public AiPeriod period() {
        return period;
    }
}
