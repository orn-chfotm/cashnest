package com.cashnest.upload.dto;

import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.UploadFailureCode;
import com.cashnest.upload.domain.UploadSourceType;
import com.cashnest.upload.domain.UploadStatus;
import java.time.Instant;

/** 업로드 한 건의 상태. */
public record UploadResponse(Long id, String fileName, UploadSourceType sourceType, UploadStatus status,
        UploadFailureCode failureCode, Integer candidateCount, Integer errorCount, Integer duplicateCount,
        DuplicateCheck duplicateCheck, Instant createdAt, Instant finishedAt, Instant expiresAt) {
}
