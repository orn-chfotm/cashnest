package com.cashnest.category.dto;

import com.cashnest.category.domain.CategoryColor;
import com.cashnest.category.domain.CategoryIcon;
import com.cashnest.category.domain.CategoryType;

// Test-phase skeleton: no constraints and no trimming yet.
public record CategoryCreateRequest(
        CategoryType type,
        String name,
        CategoryColor color,
        CategoryIcon icon
) {
}
