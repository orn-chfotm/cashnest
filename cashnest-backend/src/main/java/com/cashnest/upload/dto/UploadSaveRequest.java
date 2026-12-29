package com.cashnest.upload.dto;

import com.cashnest.ledger.dto.LedgerRequest;
import java.util.List;

/**
 * POST /api/uploads/{id}/ledgers의 요청 본문. 항목의 필드와 검증 규칙은 거래 생성과 같은 {@link LedgerRequest}를 쓴다.
 */
public record UploadSaveRequest(List<LedgerRequest> items) {
}
