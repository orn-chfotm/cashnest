package com.cashnest.ledger.dto;

import com.cashnest.ledger.domain.Tag;

public record TagResponse(Long id, String name) {

    public static TagResponse from(Tag tag) {
        return new TagResponse(tag.getId(), tag.getName());
    }
}
