package com.cashnest.category.dto;

import com.cashnest.category.domain.CategoryType;
import io.swagger.v3.oas.annotations.media.Schema;

/** GET /api/categories의 조회 조건. 주지 않은 값은 null이다. */
public record CategoryListQuery(
        @Schema(description = "카테고리 유형. 없으면 두 유형 모두 조회한다.", example = "EXPENSE")
        CategoryType type) {
}
