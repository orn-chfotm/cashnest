package com.cashnest.statistics.controller;

import com.cashnest.global.response.FailResponse;
import com.cashnest.global.response.SuccessResponse;
import com.cashnest.statistics.dto.CategoryExpenseChangeQuery;
import com.cashnest.statistics.dto.CategoryExpenseChangeResponse;
import com.cashnest.statistics.dto.CategoryExpenseQuery;
import com.cashnest.statistics.dto.CategoryExpenseResponse;
import com.cashnest.statistics.service.CategoryStatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "통계", description = "일별 수입·지출 요약 등 통계 조회")
@SecurityRequirement(name = "cookieAuth")
@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
public class CategoryStatisticsController {

    private final CategoryStatisticsService categoryStatisticsService;

    @Operation(summary = "카테고리별 지출", description = "한 달의 카테고리별 지출 금액과 비율을 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "`INVALID_INPUT`: yearMonth 형식 오류 또는 범위(2000-01~2099-12) 밖이다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @GetMapping("/category-expenses")
    public SuccessResponse<CategoryExpenseResponse> categoryExpenses(
            @AuthenticationPrincipal Long userId, @ParameterObject @Valid @ModelAttribute CategoryExpenseQuery query) {
        return SuccessResponse.of(categoryStatisticsService.categoryExpenses(userId, query));
    }

    @Operation(summary = "카테고리별 전월 대비 지출 변화", description = "한 달과 전월의 카테고리별 지출 차이와 증감률을 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "`INVALID_INPUT`: yearMonth 형식 오류 또는 범위(2000-01~2099-12) 밖이다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @GetMapping("/category-expense-changes")
    public SuccessResponse<CategoryExpenseChangeResponse> categoryExpenseChanges(
            @AuthenticationPrincipal Long userId,
            @ParameterObject @Valid @ModelAttribute CategoryExpenseChangeQuery query) {
        return SuccessResponse.of(categoryStatisticsService.categoryExpenseChanges(userId, query));
    }
}
