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

    /** 회원의 카테고리를 조회한다. 유형을 주지 않으면 두 유형 모두이고 EXPENSE가 먼저 나온다. */
    public List<CategoryResponse> list(Long userId, CategoryListQuery query) {
        return categoryQueryRepository.findAllOrdered(userId, query.type()).stream()
                .map(CategoryResponse::from)
                .toList();
    }

    /** 카테고리를 만든다. 그 유형의 맨 뒤에 놓인다. 이름·색상·아이콘이 같은 카테고리가 있어도 만든다. */
    @Transactional
    public CategoryResponse create(Long userId, CategoryCreateRequest request) {
        int sortOrder = categoryQueryRepository.findMaxSortOrder(userId, request.type()).orElse(0) + 1;
        Category saved = categoryRepository.save(request.toEntity(userId, sortOrder));
        return CategoryResponse.from(saved);
    }

    /**
     * 카테고리의 이름·색상·아이콘을 바꾼다. 유형은 바꿀 수 없다.
     *
     * @throws ApplicationException {@code CATEGORY_NOT_FOUND}: 카테고리가 없거나 다른 회원의 카테고리일 때
     */
    @Transactional
    public CategoryResponse update(Long userId, Long id, CategoryUpdateRequest request) {
        Category target = findOwned(userId, id);
        target.update(request.toUpdate());
        return CategoryResponse.from(target);
    }

    /**
     * 카테고리를 삭제한다. 거래 처리(이동·삭제)와 카테고리 삭제는 한 트랜잭션이라 함께 성공하거나 함께 실패한다.
     * 처리 방법이 없으면 그 카테고리를 쓰는 거래가 있을 때 삭제하지 않는다.
     *
     * @throws ApplicationException {@code CATEGORY_NOT_FOUND}: 카테고리가 없거나 다른 회원의 카테고리일 때,
     *         {@code CATEGORY_LAST_IN_TYPE}: 그 유형의 마지막 카테고리일 때,
     *         {@code CATEGORY_MOVE_TARGET_NOT_FOUND}: 옮길 카테고리가 없거나 다른 회원의 카테고리일 때(처리 중 삭제 포함),
     *         {@code CATEGORY_MOVE_TARGET_INVALID}: 옮길 카테고리가 삭제할 카테고리 자신이거나 다른 유형일 때,
     *         {@code CATEGORY_IN_USE}: 처리 방법 없이 거래가 쓰는 카테고리를 삭제하려 했을 때(처리 중 거래가 추가된 경우 포함)
     */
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

    /**
     * 그 카테고리를 쓰는 회원의 거래 수를 센다.
     *
     * @throws ApplicationException {@code CATEGORY_NOT_FOUND}: 카테고리가 없거나 다른 회원의 카테고리일 때
     */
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
