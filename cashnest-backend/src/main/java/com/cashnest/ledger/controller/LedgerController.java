package com.cashnest.ledger.controller;

import com.cashnest.global.response.FailResponse;
import com.cashnest.global.response.SuccessResponse;
import com.cashnest.global.response.PageResponse;
import com.cashnest.ledger.dto.LedgerRequest;
import com.cashnest.ledger.dto.LedgerResponse;
import com.cashnest.ledger.dto.LedgerSearchCondition;
import com.cashnest.ledger.service.LedgerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "거래", description = "거래 등록·조회·수정·삭제·검색")
@SecurityRequirement(name = "cookieAuth")
@RestController
@RequestMapping("/api/ledgers")
public class LedgerController {

    private final LedgerService ledgerService;

    public LedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @Operation(summary = "거래 등록", description = "로그인한 회원의 거래를 등록한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "등록 성공"),
            @ApiResponse(responseCode = "400",
                    description = "`INVALID_INPUT`: 입력값 검증 실패(`details`에 필드별 이유). "
                            + "`LEDGER_CATEGORY_TYPE_MISMATCH`: 거래 유형과 카테고리 유형이 다르다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "404",
                    description = "`CATEGORY_NOT_FOUND`: 카테고리가 없거나 다른 회원의 카테고리다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SuccessResponse<LedgerResponse> create(
            @AuthenticationPrincipal Long userId, @Valid @RequestBody LedgerRequest request) {
        return SuccessResponse.of(ledgerService.create(userId, request));
    }

    @Operation(summary = "거래 검색", description = "로그인한 회원의 거래를 조건에 맞게 페이지로 조회한다. 조건을 여러 개 주면 모두 만족하는 거래만 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공. 조건에 맞는 거래가 없으면 빈 목록이다."),
            @ApiResponse(responseCode = "400",
                    description = "`INVALID_INPUT`: 쿼리 파라미터 검증 실패(`details`에 파라미터별 이유). "
                            + "시작일이 종료일보다 늦거나, 정렬 조건이 올바르지 않은 경우를 포함한다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @GetMapping
    public SuccessResponse<PageResponse<LedgerResponse>> search(
            @AuthenticationPrincipal Long userId,
            @ParameterObject @Valid @ModelAttribute LedgerSearchCondition condition) {
        return SuccessResponse.of(ledgerService.search(userId, condition));
    }

    @Operation(summary = "거래 조회", description = "로그인한 회원의 거래 1건을 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "404",
                    description = "`LEDGER_NOT_FOUND`: 거래가 없거나 다른 회원의 거래다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @GetMapping("/{id}")
    public SuccessResponse<LedgerResponse> get(
            @AuthenticationPrincipal Long userId, @Parameter(description = "거래 id") @PathVariable Long id) {
        return SuccessResponse.of(ledgerService.get(userId, id));
    }

    @Operation(summary = "거래 수정", description = "거래를 요청 내용으로 전체 교체한다. 태그도 요청 값으로 바꾼다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수정 성공"),
            @ApiResponse(responseCode = "400",
                    description = "`INVALID_INPUT`: 입력값 검증 실패(`details`에 필드별 이유). "
                            + "`LEDGER_CATEGORY_TYPE_MISMATCH`: 거래 유형과 카테고리 유형이 다르다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "404",
                    description = "`LEDGER_NOT_FOUND`: 거래가 없거나 다른 회원의 거래다. "
                            + "`CATEGORY_NOT_FOUND`: 카테고리가 없거나 다른 회원의 카테고리다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @PutMapping("/{id}")
    public SuccessResponse<LedgerResponse> update(
            @AuthenticationPrincipal Long userId, @Parameter(description = "거래 id") @PathVariable Long id,
            @Valid @RequestBody LedgerRequest request) {
        return SuccessResponse.of(ledgerService.update(userId, id, request));
    }

    @Operation(summary = "거래 삭제", description = "로그인한 회원의 거래를 삭제한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "삭제 성공"),
            @ApiResponse(responseCode = "404",
                    description = "`LEDGER_NOT_FOUND`: 거래가 없거나 다른 회원의 거래다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long userId, @Parameter(description = "거래 id") @PathVariable Long id) {
        ledgerService.delete(userId, id);
    }
}
