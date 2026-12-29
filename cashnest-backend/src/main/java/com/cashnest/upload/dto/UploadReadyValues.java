package com.cashnest.upload.dto;

import com.cashnest.upload.domain.DuplicateCheck;
import java.time.Instant;

/** READY로 바꿀 때 저장하는 값. {@code result}는 후보 목록의 JSON이다. */
public record UploadReadyValues(String result, int candidateCount, int errorCount, int duplicateCount,
        DuplicateCheck duplicateCheck, Instant finishedAt, Instant expiresAt) {
}
