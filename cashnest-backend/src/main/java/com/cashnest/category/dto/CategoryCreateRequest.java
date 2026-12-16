package com.cashnest.category.dto;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryColor;
import com.cashnest.category.domain.CategoryIcon;
import com.cashnest.category.domain.CategoryType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CategoryCreateRequest(
        @NotNull(message = "카테고리 유형을 선택해주세요.")
        CategoryType type,

        @NotBlank(message = "카테고리 이름을 입력해주세요.")
        @Size(max = 20, message = "카테고리 이름은 {max}자 이하로 입력해주세요.")
        String name,

        @NotNull(message = "색상을 선택해주세요.")
        CategoryColor color,

        @NotNull(message = "아이콘을 선택해주세요.")
        CategoryIcon icon
) {
    public CategoryCreateRequest {
        name = name == null ? null : name.trim();
    }

    public Category toEntity(Long userId, int sortOrder) {
        return Category.create(userId, type, name, color, icon, sortOrder);
    }
}
