package com.cashnest.ledger.service;

import com.cashnest.ledger.dto.TagSearchCondition;
import com.cashnest.ledger.dto.TagSuggestionResponse;
import com.cashnest.ledger.repository.TagQueryRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TagService {

    private static final int SUGGESTION_LIMIT = 20;

    private final TagQueryRepository tagQueryRepository;

    public TagService(TagQueryRepository tagQueryRepository) {
        this.tagQueryRepository = tagQueryRepository;
    }

    public List<TagSuggestionResponse> suggest(Long userId, TagSearchCondition condition) {
        return tagQueryRepository.findSuggestions(userId, condition.keyword(), SUGGESTION_LIMIT);
    }
}
