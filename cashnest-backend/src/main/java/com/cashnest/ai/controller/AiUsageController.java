package com.cashnest.ai.controller;

import com.cashnest.ai.dto.AiUsagesResponse;
import com.cashnest.ai.service.AiUsageService;
import com.cashnest.global.response.SuccessResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "AI", description = "AI 사용량 조회")
@SecurityRequirement(name = "cookieAuth")
@RestController
@RequiredArgsConstructor
public class AiUsageController {

    private final AiUsageService aiUsageService;

    @Operation(summary = "AI 사용량 조회", description = "로그인한 사용자의 기능별 이번 기간 AI 사용량을 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공")
    })
    @GetMapping("/api/ai/usages")
    public SuccessResponse<AiUsagesResponse> usages(@AuthenticationPrincipal Long userId) {
        return SuccessResponse.of(aiUsageService.getUsages(userId));
    }
}
