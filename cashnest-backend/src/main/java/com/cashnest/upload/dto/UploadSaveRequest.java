package com.cashnest.upload.dto;

import com.cashnest.ledger.dto.LedgerRequest;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * POST /api/uploads/{id}/ledgers의 요청 본문. 항목의 필드와 검증 규칙은 거래 생성과 같은 {@link LedgerRequest}를 쓴다.
 * 다만 태그는 받지 않아 항목의 {@code tags}는 읽지 않고 버린다.
 */
public record UploadSaveRequest(
        @NotEmpty(message = "등록할 거래가 없습니다.")
        @Size(max = 1000, message = "한 번에 {max}건까지 등록할 수 있습니다.")
        @JsonIgnoreProperties("tags")
        List<@NotNull(message = "거래 내용이 비어 있습니다.") @Valid LedgerRequest> items
) {
}
