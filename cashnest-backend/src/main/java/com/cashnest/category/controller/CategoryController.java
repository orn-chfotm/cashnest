package com.cashnest.category.controller;

import com.cashnest.category.dto.CategoryCreateRequest;
import com.cashnest.category.dto.CategoryDeleteQuery;
import com.cashnest.category.dto.CategoryListQuery;
import com.cashnest.category.dto.LedgerCountResponse;
import com.cashnest.category.dto.CategoryResponse;
import com.cashnest.category.dto.CategoryUpdateRequest;
import com.cashnest.category.service.CategoryService;
import com.cashnest.global.response.FailResponse;
import com.cashnest.global.response.SuccessResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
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

@Tag(name = "카테고리", description = "카테고리 조회·생성·수정·삭제, 카테고리를 쓰는 거래 수 조회")
@SecurityRequirement(name = "cookieAuth")
@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @Operation(summary = "카테고리 목록 조회", description = "로그인한 회원의 카테고리를 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "400", description = "`INVALID_INPUT`: type 쿼리 형식 오류(`details`에 파라미터별 이유).",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @GetMapping
    public SuccessResponse<List<CategoryResponse>> list(
            @AuthenticationPrincipal Long userId, @ParameterObject @Valid @ModelAttribute CategoryListQuery query) {
        return SuccessResponse.of(categoryService.list(userId, query));
    }

    @Operation(summary = "카테고리 생성", description = "로그인한 회원의 카테고리를 만든다. 그 유형의 맨 뒤에 놓인다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "생성 성공"),
            @ApiResponse(responseCode = "400", description = "`INVALID_INPUT`: 입력값 검증 실패(`details`에 필드별 이유).",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SuccessResponse<CategoryResponse> create(
            @AuthenticationPrincipal Long userId, @Valid @RequestBody CategoryCreateRequest request) {
        return SuccessResponse.of(categoryService.create(userId, request));
    }

    @Operation(summary = "카테고리 수정", description = "카테고리의 이름·색상·아이콘을 바꾼다. 유형은 바꿀 수 없다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "수정 성공"),
            @ApiResponse(responseCode = "400", description = "`INVALID_INPUT`: 입력값 검증 실패(`details`에 필드별 이유).",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "404",
                    description = "`CATEGORY_NOT_FOUND`: 카테고리가 없거나 다른 회원의 카테고리다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @PutMapping("/{id}")
    public SuccessResponse<CategoryResponse> update(
            @AuthenticationPrincipal Long userId, @Parameter(description = "카테고리 id") @PathVariable Long id,
            @Valid @RequestBody CategoryUpdateRequest request) {
        return SuccessResponse.of(categoryService.update(userId, id, request));
    }

    @Operation(summary = "카테고리 삭제",
            description = "카테고리를 삭제한다. 그 카테고리를 쓰는 거래는 옮기거나 함께 삭제한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "삭제 성공"),
            @ApiResponse(responseCode = "400",
                    description = "`INVALID_INPUT`: 쿼리 검증 실패(ledgerAction 값 오류, MOVE인데 targetCategoryId 없음, "
                            + "MOVE가 아닌데 targetCategoryId 있음). "
                            + "`CATEGORY_MOVE_TARGET_INVALID`: 옮길 카테고리가 다른 유형이거나 삭제할 카테고리 자신이다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "404",
                    description = "`CATEGORY_NOT_FOUND`: 카테고리가 없거나 다른 회원의 카테고리다. "
                            + "`CATEGORY_MOVE_TARGET_NOT_FOUND`: 거래를 옮길 카테고리가 없거나 다른 회원의 카테고리다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "409",
                    description = "`CATEGORY_LAST_IN_TYPE`: 그 유형의 마지막 카테고리다. "
                            + "`CATEGORY_IN_USE`: 처리 방법 없이 거래가 쓰는 카테고리를 삭제하려 했다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal Long userId, @Parameter(description = "카테고리 id") @PathVariable Long id,
            @ParameterObject @Valid @ModelAttribute CategoryDeleteQuery query) {
        categoryService.delete(userId, id, query);
    }

    @Operation(summary = "카테고리 사용 거래 수 조회", description = "그 카테고리를 쓰는 로그인한 회원의 거래 수를 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "404",
                    description = "`CATEGORY_NOT_FOUND`: 카테고리가 없거나 다른 회원의 카테고리다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @GetMapping("/{id}/ledger-count")
    public SuccessResponse<LedgerCountResponse> ledgerCount(
            @AuthenticationPrincipal Long userId, @Parameter(description = "카테고리 id") @PathVariable Long id) {
        return SuccessResponse.of(categoryService.ledgerCount(userId, id));
    }
}
