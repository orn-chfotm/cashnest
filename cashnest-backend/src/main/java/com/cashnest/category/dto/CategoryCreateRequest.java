package com.cashnest.category.dto;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryIcon;
import com.cashnest.category.domain.CategoryType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.Locale;

/** POST /api/categories의 요청 본문. */
public record CategoryCreateRequest(
        @Schema(example = "EXPENSE")
        @NotNull(message = "카테고리 유형을 선택해주세요.")
        CategoryType type,

        @Schema(description = "카테고리 이름. 앞뒤 공백은 제거한다.", example = "배달")
        @NotBlank(message = "카테고리 이름을 입력해주세요.")
        @Size(max = 20, message = "카테고리 이름은 {max}자 이하로 입력해주세요.")
        String name,

        @Schema(description = "색상(#RRGGBB). 앞뒤 공백을 제거하고 대문자로 바꿔 저장한다.", example = "#EF4444")
        @NotBlank(message = "색상을 선택해주세요.")
        @Pattern(regexp = "^#[0-9A-F]{6}$", message = "색상 형식이 올바르지 않습니다.")
        String color,

        @Schema(example = "PIZZA")
        @NotNull(message = "아이콘을 선택해주세요.")
        CategoryIcon icon
) {
    public CategoryCreateRequest {
        name = name == null ? null : name.trim();
        color = color == null ? null : color.strip().toUpperCase(Locale.ROOT);
    }

    public Category toEntity(Long userId, int sortOrder) {
        return Category.create(userId, type, name, color, icon, sortOrder);
    }
}
