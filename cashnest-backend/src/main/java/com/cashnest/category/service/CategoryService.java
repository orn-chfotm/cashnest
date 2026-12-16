package com.cashnest.category.service;

import com.cashnest.category.dto.CategoryCreateRequest;
import com.cashnest.category.dto.CategoryListQuery;
import com.cashnest.category.dto.CategoryResponse;
import com.cashnest.category.dto.CategoryUpdateRequest;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Test-phase skeleton: every method is unimplemented (answers 500 until the implement phase).
@Service
@Transactional(readOnly = true)
public class CategoryService {

    public List<CategoryResponse> list(Long userId, CategoryListQuery query) {
        throw new UnsupportedOperationException("not implemented");
    }

    @Transactional
    public CategoryResponse create(Long userId, CategoryCreateRequest request) {
        throw new UnsupportedOperationException("not implemented");
    }

    @Transactional
    public CategoryResponse update(Long userId, Long id, CategoryUpdateRequest request) {
        throw new UnsupportedOperationException("not implemented");
    }

    @Transactional
    public void delete(Long userId, Long id) {
        throw new UnsupportedOperationException("not implemented");
    }
}
