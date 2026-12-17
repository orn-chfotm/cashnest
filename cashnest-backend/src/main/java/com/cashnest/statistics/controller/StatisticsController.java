package com.cashnest.statistics.controller;

import com.cashnest.global.response.SuccessResponse;
import com.cashnest.statistics.dto.DailySummaryQuery;
import com.cashnest.statistics.dto.DailySummaryResponse;
import com.cashnest.statistics.service.StatisticsService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/statistics")
public class StatisticsController {

    private final StatisticsService statisticsService;

    public StatisticsController(StatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @GetMapping("/daily-summary")
    public SuccessResponse<DailySummaryResponse> dailySummary(
            @AuthenticationPrincipal Long userId, @Valid @ModelAttribute DailySummaryQuery query) {
        return SuccessResponse.of(statisticsService.dailySummary(userId, query));
    }
}
