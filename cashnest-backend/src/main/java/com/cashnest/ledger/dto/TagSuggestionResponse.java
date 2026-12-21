package com.cashnest.ledger.dto;

import com.querydsl.core.annotations.QueryProjection;
import java.time.Instant;

/** A tag of the autocomplete list: how many ledgers use it and when it was linked last (UTC). */
public record TagSuggestionResponse(Long id, String name, long usageCount, Instant lastUsedAt) {

    @QueryProjection
    public TagSuggestionResponse {
    }
}
