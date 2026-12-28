package com.cashnest.ai.domain;

import com.cashnest.global.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/** 회원·기능·기간별 AI 사용량. */
@Entity
@Table(name = "ai_usages")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AiUsage extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private AiFeature feature;

    @Column(name = "period_start", nullable = false, updatable = false)
    private LocalDate periodStart;

    @Column(name = "used_count", nullable = false)
    private int usedCount;

    private AiUsage(Long userId, AiFeature feature, LocalDate periodStart, int usedCount) {
        this.userId = userId;
        this.feature = feature;
        this.periodStart = periodStart;
        this.usedCount = usedCount;
    }

    /** 그 기간의 첫 사용(1회)을 나타내는 행. */
    public static AiUsage first(Long userId, AiFeature feature, LocalDate periodStart) {
        return new AiUsage(userId, feature, periodStart, 1);
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public AiFeature getFeature() {
        return feature;
    }

    public LocalDate getPeriodStart() {
        return periodStart;
    }

    public int getUsedCount() {
        return usedCount;
    }
}
