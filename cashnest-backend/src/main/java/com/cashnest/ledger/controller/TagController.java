package com.cashnest.ledger.controller;

import com.cashnest.global.response.FailResponse;
import com.cashnest.global.response.SuccessResponse;
import com.cashnest.ledger.dto.TagSearchCondition;
import com.cashnest.ledger.dto.TagSuggestionResponse;
import com.cashnest.ledger.service.TagService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "태그", description = "거래에 붙인 태그 추천")
@SecurityRequirement(name = "cookieAuth")
@RestController
@RequestMapping("/api/tags")
public class TagController {

    private final TagService tagService;

    public TagController(TagService tagService) {
        this.tagService = tagService;
    }

    @Operation(summary = "태그 추천", description = "거래에 1건 이상 붙은 내 태그를 최근에 쓴 순서로 최대 20개 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공. 조건에 맞는 태그가 없으면 빈 목록이다."),
            @ApiResponse(responseCode = "400", description = "`INVALID_INPUT`: 쿼리 파라미터 검증 실패(`details`에 파라미터별 이유).",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @GetMapping
    public SuccessResponse<List<TagSuggestionResponse>> suggest(
            @AuthenticationPrincipal Long userId,
            @ParameterObject @Valid @ModelAttribute TagSearchCondition condition) {
        return SuccessResponse.of(tagService.suggest(userId, condition));
    }
}
