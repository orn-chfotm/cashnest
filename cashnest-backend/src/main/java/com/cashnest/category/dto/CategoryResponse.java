package com.cashnest.category.dto;

import com.cashnest.category.domain.CategoryColor;
import com.cashnest.category.domain.CategoryIcon;
import com.cashnest.category.domain.CategoryType;

public record CategoryResponse(
        Long id,
        CategoryType type,
        String name,
        CategoryColor color,
        CategoryIcon icon
) {
}
