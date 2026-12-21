package com.cashnest.ledger.repository;

import com.cashnest.ledger.dto.TagSuggestionResponse;
import java.util.List;

public interface TagQueryRepository {

    /**
     * The member's tags that have at least one link, newest link first (then id ascending), at most {@code limit}.
     * With a keyword only names starting with it (case ignored, % and _ literal) are listed, and the tag whose name
     * equals the keyword (case ignored) comes first.
     */
    List<TagSuggestionResponse> findSuggestions(Long userId, String keyword, int limit);
}
