package com.cashnest.category.controller;

import com.cashnest.category.dto.CategoryCreateRequest;
import com.cashnest.category.dto.CategoryDeleteQuery;
import com.cashnest.category.dto.CategoryListQuery;
import com.cashnest.category.dto.LedgerCountResponse;
import com.cashnest.category.dto.CategoryResponse;
import com.cashnest.category.dto.CategoryUpdateRequest;
import com.cashnest.category.service.CategoryService;
import com.cashnest.global.response.SuccessResponse;
import jakarta.validation.Valid;
import java.util.List;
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

@RestController
@RequestMapping("/api/categories")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @GetMapping
    public SuccessResponse<List<CategoryResponse>> list(
            @AuthenticationPrincipal Long userId, @Valid @ModelAttribute CategoryListQuery query) {
        return SuccessResponse.of(categoryService.list(userId, query));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SuccessResponse<CategoryResponse> create(
            @AuthenticationPrincipal Long userId, @Valid @RequestBody CategoryCreateRequest request) {
        return SuccessResponse.of(categoryService.create(userId, request));
    }

    @PutMapping("/{id}")
    public SuccessResponse<CategoryResponse> update(
            @AuthenticationPrincipal Long userId, @PathVariable Long id,
            @Valid @RequestBody CategoryUpdateRequest request) {
        return SuccessResponse.of(categoryService.update(userId, id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal Long userId, @PathVariable Long id,
            @Valid @ModelAttribute CategoryDeleteQuery query) {
        categoryService.delete(userId, id, query);
    }

    @GetMapping("/{id}/ledger-count")
    public SuccessResponse<LedgerCountResponse> ledgerCount(
            @AuthenticationPrincipal Long userId, @PathVariable Long id) {
        return SuccessResponse.of(categoryService.ledgerCount(userId, id));
    }
}
