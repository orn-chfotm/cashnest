package com.cashnest.category.dto;

import io.swagger.v3.oas.annotations.media.Schema;

/** GET /api/categories/{id}/ledger-count의 응답. */
public record LedgerCountResponse(
        @Schema(description = "그 카테고리를 쓰는 내 거래 수", example = "30")
        long ledgerCount) {
}
