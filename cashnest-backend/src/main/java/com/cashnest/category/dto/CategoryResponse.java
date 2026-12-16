package com.cashnest.category.dto;

import com.cashnest.category.domain.Category;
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
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getType(), category.getName(), category.getColor(),
                category.getIcon());
    }
}
