package com.cashnest.category.repository;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryType;
import java.util.List;
import java.util.Optional;

public interface CategoryQueryRepository {

    /** 사용자의 카테고리를 유형, sort_order, id 오름차순으로 조회한다. type이 null이면 두 유형 모두다. */
    List<Category> findAllOrdered(Long userId, CategoryType type);

    /** 사용자의 그 유형 카테고리 중 sort_order의 최댓값. 카테고리가 없으면 빈 값이다. */
    Optional<Integer> findMaxSortOrder(Long userId, CategoryType type);
}
