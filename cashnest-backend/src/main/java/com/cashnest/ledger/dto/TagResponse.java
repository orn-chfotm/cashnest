package com.cashnest.ledger.dto;

import com.cashnest.ledger.domain.Tag;
import io.swagger.v3.oas.annotations.media.Schema;

/** 거래 응답({@link LedgerResponse})에 포함되는 태그. */
public record TagResponse(
        @Schema(example = "3")
        Long id,

        @Schema(example = "점심")
        String name
) {

    public static TagResponse from(Tag tag) {
        return new TagResponse(tag.getId(), tag.getName());
    }
}
