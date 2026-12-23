package com.cashnest.ledger.repository;

import com.cashnest.ledger.dto.TagSuggestionResponse;
import java.util.List;

public interface TagQueryRepository {

    /**
     * 사용자의 태그 중 연결이 하나 이상 있는 것을 최근 연결순(그다음 id 오름차순)으로 최대 {@code limit}개 조회한다.
     * 키워드가 있으면 그 키워드로 시작하는 이름(대소문자 무시, % 와 _ 는 문자 그대로)만 나열하고, 이름이
     * 키워드와 같은(대소문자 무시) 태그를 맨 앞에 둔다.
     */
    List<TagSuggestionResponse> findSuggestions(Long userId, String keyword, int limit);
}
