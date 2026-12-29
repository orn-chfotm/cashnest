package com.cashnest.upload.dto;

import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.Upload;
import com.cashnest.upload.domain.UploadFailureCode;
import com.cashnest.upload.domain.UploadSourceType;
import com.cashnest.upload.domain.UploadStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

/** 업로드 API가 돌려주는 업로드 한 건의 상태. */
public record UploadResponse(
        @Schema(example = "5")
        Long id,

        @Schema(description = "경로와 제어 문자를 뺀 파일 이름", example = "card-12.xlsx")
        String fileName,

        @Schema(example = "SPREADSHEET")
        UploadSourceType sourceType,

        @Schema(example = "READY")
        UploadStatus status,

        @Schema(description = "FAILED일 때만 값이 있다.")
        UploadFailureCode failureCode,

        @Schema(description = "후보 수. READY일 때만 값이 있다.", example = "42")
        Integer candidateCount,

        @Schema(description = "오류가 있는 후보 수. READY일 때만 값이 있다.", example = "2")
        Integer errorCount,

        @Schema(description = "중복 의심(SUSPECTED) 후보 수. READY일 때만 값이 있다.", example = "3")
        Integer duplicateCount,

        @Schema(description = "READY일 때만 값이 있다.", example = "DONE")
        DuplicateCheck duplicateCheck,

        @Schema(example = "2026-12-29T03:00:00Z")
        Instant createdAt,

        @Schema(description = "처리가 끝난 시각. READY와 FAILED에만 있다.", example = "2026-12-29T03:04:10Z")
        Instant finishedAt,

        @Schema(description = "보관이 끝나는 시각(finishedAt부터 7일). READY와 FAILED에만 있다.",
                example = "2027-01-05T03:04:10Z")
        Instant expiresAt
) {

    public static UploadResponse from(Upload upload) {
        return new UploadResponse(upload.getId(), upload.getFileName(), upload.getSourceType(), upload.getStatus(),
                upload.getFailureCode(), upload.getCandidateCount(), upload.getErrorCount(),
                upload.getDuplicateCount(), upload.getDuplicateCheck(), upload.getCreatedAt(), upload.getFinishedAt(),
                upload.getExpiresAt());
    }
}
