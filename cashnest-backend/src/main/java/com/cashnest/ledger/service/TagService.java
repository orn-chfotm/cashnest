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

    /**
     * 거래에 1건 이상 붙은 내 태그를 최근에 쓴 순서로 최대 20개 추천한다. 검색어가 있으면 그 글자로 시작하는 태그만 조회하며,
     * 이름이 검색어와 같은 태그는 맨 앞에 둔다.
     */
    public List<TagSuggestionResponse> suggest(Long userId, TagSearchCondition condition) {
        return tagQueryRepository.findSuggestions(userId, condition.keyword(), SUGGESTION_LIMIT);
    }
}
