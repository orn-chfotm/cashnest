package com.cashnest.category.repository;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryType;
import java.util.List;
import java.util.Optional;

public interface CategoryQueryRepository {

    /** The member's categories ordered by sort_order then id. A null type means both types. */
    List<Category> findAllOrdered(Long userId, CategoryType type);

    Optional<Integer> findMaxSortOrder(Long userId, CategoryType type);
}
