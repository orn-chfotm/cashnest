package com.cashnest.upload.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** 업로드를 거래로 저장한 결과. */
public record UploadSaveResponse(
        @Schema(description = "저장한 거래 수", example = "40")
        int savedCount
) {
}
