package com.cashnest.category.dto;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryIcon;
import com.cashnest.category.domain.CategoryType;
import io.swagger.v3.oas.annotations.media.Schema;

/** 카테고리 응답. 가입 때 복사된 기본 카테고리와 사용자가 만든 카테고리는 구별하지 않는다. */
public record CategoryResponse(
        @Schema(example = "1")
        Long id,

        @Schema(example = "EXPENSE")
        CategoryType type,

        @Schema(example = "식비")
        String name,

        @Schema(description = "색상(#RRGGBB, 대문자)", example = "#F97316")
        String color,

        @Schema(description = "아이콘 코드. 그림은 FE가 코드로 정한다.", example = "UTENSILS")
        CategoryIcon icon
) {
    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getType(), category.getName(), category.getColor(),
                category.getIcon());
    }
}
