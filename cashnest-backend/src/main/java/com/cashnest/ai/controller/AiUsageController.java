package com.cashnest.ai.controller;

import com.cashnest.ai.dto.AiUsagesResponse;
import com.cashnest.ai.service.AiUsageService;
import com.cashnest.global.response.SuccessResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AiUsageController {

    private final AiUsageService aiUsageService;

    @GetMapping("/api/ai/usages")
    public SuccessResponse<AiUsagesResponse> usages(@AuthenticationPrincipal Long userId) {
        return SuccessResponse.of(aiUsageService.getUsages(userId));
    }
}
