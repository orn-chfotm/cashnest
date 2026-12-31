package com.cashnest.upload.domain;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 후보의 중복 표시. */
public record CandidateDuplicate(
        @Schema(example = "SUSPECTED")
        DuplicateStatus status,

        @Schema(description = "의심한 이유. 서버가 직접 표시했으면 고정 문장, AI가 의심했으면 AI가 적은 문장. UNCHECKED면 null", example = "같은 날 같은 가게에서 같은 금액을 썼습니다.")
        String reason,

        @Schema(description = "비슷한 거래의 전체 수", example = "1")
        int matchCount,

        @Schema(description = "비슷한 거래. 날짜가 가까운 순으로 최대 3건")
        List<DuplicateMatch> matches
) {
}
