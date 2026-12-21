package com.cashnest.ledger.dto;

import jakarta.validation.constraints.Size;
import java.text.Normalizer;

/** Query of GET /api/tags. The keyword is NFC and trimmed; blank means no keyword. */
public record TagSearchCondition(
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
