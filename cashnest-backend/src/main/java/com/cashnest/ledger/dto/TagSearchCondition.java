package com.cashnest.ledger.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import java.text.Normalizer;

/** GET /api/tags의 조회 조건. keyword는 NFC 정규화·앞뒤 공백 제거 후 쓰며 빈 값이면 null이다. */
public record TagSearchCondition(
        @Schema(description = "태그 이름이 시작하는 글자. 대소문자를 무시하며 없으면 모든 태그를 조회한다.", example = "점")
        @Size(max = 20, message = "검색어는 {max}자 이하로 입력해주세요.")
        String keyword
) {
    public TagSearchCondition {
        if (keyword != null) {
            keyword = Normalizer.normalize(keyword, Normalizer.Form.NFC).strip();
            keyword = keyword.isEmpty() ? null : keyword;
        }
    }
}
