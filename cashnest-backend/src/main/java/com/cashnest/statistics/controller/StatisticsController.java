package com.cashnest.statistics.controller;

import com.cashnest.global.response.FailResponse;
import com.cashnest.global.response.SuccessResponse;
import com.cashnest.statistics.dto.DailySummaryQuery;
import com.cashnest.statistics.dto.DailySummaryResponse;
import com.cashnest.statistics.dto.MonthlySummaryQuery;
import com.cashnest.statistics.dto.MonthlySummaryResponse;
import com.cashnest.statistics.dto.MonthlyTrendQuery;
import com.cashnest.statistics.dto.MonthlyTrendResponse;
import com.cashnest.statistics.service.StatisticsService;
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
public class StatisticsController {

    private final StatisticsService statisticsService;

    @Operation(summary = "일별 수입·지출 요약", description = "한 달의 일별 수입·지출·거래 수와 월 합계를 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "`INVALID_INPUT`: yearMonth 형식 오류 또는 범위(2000-01~2099-12) 밖이다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @GetMapping("/daily-summary")
    public SuccessResponse<DailySummaryResponse> dailySummary(
            @AuthenticationPrincipal Long userId, @ParameterObject @Valid @ModelAttribute DailySummaryQuery query) {
        return SuccessResponse.of(statisticsService.dailySummary(userId, query));
    }

    @Operation(summary = "월 수입·지출 요약", description = "한 달의 수입·지출 합계와 잔액을 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "`INVALID_INPUT`: yearMonth 형식 오류 또는 범위(2000-01~2099-12) 밖이다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @GetMapping("/monthly-summary")
    public SuccessResponse<MonthlySummaryResponse> monthlySummary(
            @AuthenticationPrincipal Long userId, @ParameterObject @Valid @ModelAttribute MonthlySummaryQuery query) {
        return SuccessResponse.of(statisticsService.monthlySummary(userId, query));
    }

    @Operation(summary = "월별 수입·지출 추이", description = "기준 월을 포함한 최근 몇 개월의 월별 수입·지출을 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "`INVALID_INPUT`: yearMonth 형식 오류, 범위(2000-01~2099-12) 밖, 또는 months가 6~12 밖이다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @GetMapping("/monthly-trend")
    public SuccessResponse<MonthlyTrendResponse> monthlyTrend(
            @AuthenticationPrincipal Long userId, @ParameterObject @Valid @ModelAttribute MonthlyTrendQuery query) {
        return SuccessResponse.of(statisticsService.monthlyTrend(userId, query));
    }
}
