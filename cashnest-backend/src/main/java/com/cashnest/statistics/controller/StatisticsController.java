package com.cashnest.statistics.controller;

import com.cashnest.global.response.SuccessResponse;
import com.cashnest.statistics.dto.DailySummaryQuery;
import com.cashnest.statistics.dto.DailySummaryResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/statistics")
public class StatisticsController {

    /** Skeleton: returns an empty month. The service and repository are added in the implementation step. */
    @GetMapping("/daily-summary")
    public SuccessResponse<DailySummaryResponse> dailySummary(
            @AuthenticationPrincipal Long userId, @Valid @ModelAttribute DailySummaryQuery query) {
        return SuccessResponse.of(new DailySummaryResponse("", 0, 0, List.of()));
    }
}
