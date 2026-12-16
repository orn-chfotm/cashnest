package com.cashnest.category.dto;

import com.cashnest.category.domain.CategoryColor;
import com.cashnest.category.domain.CategoryIcon;

// Test-phase skeleton: no constraints and no trimming yet.
public record CategoryUpdateRequest(
        String name,
        CategoryColor color,
        CategoryIcon icon
) {
}
