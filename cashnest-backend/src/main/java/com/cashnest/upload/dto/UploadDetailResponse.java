package com.cashnest.upload.dto;

import com.cashnest.upload.domain.UploadCandidate;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** GET /api/uploads/{id}의 응답. */
public record UploadDetailResponse(
        UploadResponse upload,

        @Schema(description = "등록 후보. 파일에 나온 순서(rowNumber 오름차순)다.")
        List<UploadCandidate> candidates
) {
}
