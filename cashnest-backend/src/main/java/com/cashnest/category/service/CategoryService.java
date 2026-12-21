package com.cashnest.category.service;

import com.cashnest.category.code.CategoryExceptionCode;
import com.cashnest.category.domain.Category;
import com.cashnest.category.dto.CategoryCreateRequest;
import com.cashnest.category.dto.CategoryDeleteQuery;
import com.cashnest.category.dto.CategoryListQuery;
import com.cashnest.category.dto.LedgerCountResponse;
import com.cashnest.category.dto.CategoryResponse;
import com.cashnest.category.dto.CategoryUpdateRequest;
import com.cashnest.category.repository.CategoryQueryRepository;
import com.cashnest.category.repository.CategoryRepository;
import com.cashnest.global.error.exception.ApplicationException;
import java.util.List;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CategoryService {

    private static final String LEDGER_FK = "fk_ledgers_category";

    private final CategoryRepository categoryRepository;
    private final CategoryQueryRepository categoryQueryRepository;
    private final CategoryUsageHandler usageHandler;

    public CategoryService(CategoryRepository categoryRepository, CategoryQueryRepository categoryQueryRepository,
                           CategoryUsageHandler usageHandler) {
        this.categoryRepository = categoryRepository;
        this.categoryQueryRepository = categoryQueryRepository;
        this.usageHandler = usageHandler;
    }

    public List<CategoryResponse> list(Long userId, CategoryListQuery query) {
        return categoryQueryRepository.findAllOrdered(userId, query.type()).stream()
                .map(CategoryResponse::from)
                .toList();
    }

    @Transactional
    public CategoryResponse create(Long userId, CategoryCreateRequest request) {
        int sortOrder = categoryQueryRepository.findMaxSortOrder(userId, request.type()).orElse(0) + 1;
        Category saved = categoryRepository.save(request.toEntity(userId, sortOrder));
        return CategoryResponse.from(saved);
    }

    @Transactional
    public CategoryResponse update(Long userId, Long id, CategoryUpdateRequest request) {
        Category target = findOwned(userId, id);
        target.update(request.toUpdate());
        return CategoryResponse.from(target);
    }

    @Transactional
    public void delete(Long userId, Long id, CategoryDeleteQuery query) {
        Category target = findOwned(userId, id);
        if (categoryRepository.countByUserIdAndType(userId, target.getType()) <= 1) {
            throw new ApplicationException(CategoryExceptionCode.CATEGORY_LAST_IN_TYPE);
        }
        if (query.ledgerAction() == CategoryDeleteQuery.LedgerAction.MOVE) {
            moveLedgers(userId, target, query.targetCategoryId());
        } else if (query.ledgerAction() == CategoryDeleteQuery.LedgerAction.DELETE) {
            usageHandler.deleteLedgers(userId, id);
        }
        categoryRepository.delete(target);
        try {
            categoryRepository.flush();
        } catch (DataIntegrityViolationException e) {
            if (isViolationOf(e, LEDGER_FK)) {
                throw new ApplicationException(CategoryExceptionCode.CATEGORY_IN_USE, e);
            }
            throw e;
        }
    }

    private void moveLedgers(Long userId, Category source, Long targetId) {
        Category to = categoryRepository.findByIdAndUserId(targetId, userId)
                .orElseThrow(() -> new ApplicationException(CategoryExceptionCode.CATEGORY_MOVE_TARGET_NOT_FOUND));
        if (to.getId().equals(source.getId()) || to.getType() != source.getType()) {
            throw new ApplicationException(CategoryExceptionCode.CATEGORY_MOVE_TARGET_INVALID);
        }
        try {
            usageHandler.moveLedgers(userId, source.getId(), to);
        } catch (DataIntegrityViolationException e) {
            // The target was deleted after it was found: the same constraint, told apart by this step.
            if (isViolationOf(e, LEDGER_FK)) {
                throw new ApplicationException(CategoryExceptionCode.CATEGORY_MOVE_TARGET_NOT_FOUND, e);
            }
            throw e;
        }
    }

    public LedgerCountResponse ledgerCount(Long userId, Long id) {
        findOwned(userId, id);
        return new LedgerCountResponse(usageHandler.countLedgers(userId, id));
    }

    private Category findOwned(Long userId, Long id) {
        return categoryRepository.findByIdAndUserId(id, userId)
                .orElseThrow(() -> new ApplicationException(CategoryExceptionCode.CATEGORY_NOT_FOUND));
    }

    // Hibernate reports the violated constraint name in the cause chain.
    private boolean isViolationOf(Throwable error, String constraintName) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve && constraintName.equalsIgnoreCase(cve.getConstraintName())) {
                return true;
            }
        }
        return false;
    }
}
