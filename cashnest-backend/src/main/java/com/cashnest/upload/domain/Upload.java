package com.cashnest.upload.domain;

import com.cashnest.global.domain.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

/**
 * 접수한 파일 1개의 상태와 등록 후보. 접수한 뒤의 상태 변경은 Entity가 아니라 조건부 UPDATE로만 한다
 * (데이터 모델 §8).
 */
@Entity
@Table(name = "uploads")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Upload extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UploadStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 20, updatable = false)
    private UploadSourceType sourceType;

    @Column(name = "file_name", nullable = false, updatable = false)
    private String fileName;

    @Enumerated(EnumType.STRING)
    @Column(name = "failure_code", length = 30)
    private UploadFailureCode failureCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "duplicate_check", length = 20)
    private DuplicateCheck duplicateCheck;

    @Column(columnDefinition = "text")
    private String result;

    @Column(name = "candidate_count")
    private Integer candidateCount;

    @Column(name = "error_count")
    private Integer errorCount;

    @Column(name = "duplicate_count")
    private Integer duplicateCount;

    @Column(name = "usage_period_start")
    private LocalDate usagePeriodStart;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "expires_at")
    private Instant expiresAt;

    private Upload(Long userId, UploadSourceType sourceType, String fileName, LocalDate usagePeriodStart) {
        this.userId = userId;
        this.status = UploadStatus.QUEUED;
        this.sourceType = sourceType;
        this.fileName = fileName;
        this.usagePeriodStart = usagePeriodStart;
    }

    /** 순서 대기 상태의 새 업로드. usagePeriodStart는 예약이 없으면 null이다. */
    public static Upload queued(Long userId, UploadSourceType sourceType, String fileName,
            LocalDate usagePeriodStart) {
        return new Upload(userId, sourceType, fileName, usagePeriodStart);
    }

    public Long getId() {
        return id;
    }

    public UploadStatus getStatus() {
        return status;
    }

    public UploadSourceType getSourceType() {
        return sourceType;
    }

    public String getFileName() {
        return fileName;
    }

    public UploadFailureCode getFailureCode() {
        return failureCode;
    }

    public DuplicateCheck getDuplicateCheck() {
        return duplicateCheck;
    }

    public String getResult() {
        return result;
    }

    public Integer getCandidateCount() {
        return candidateCount;
    }

    public Integer getErrorCount() {
        return errorCount;
    }

    public Integer getDuplicateCount() {
        return duplicateCount;
    }

    public Instant getFinishedAt() {
        return finishedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
