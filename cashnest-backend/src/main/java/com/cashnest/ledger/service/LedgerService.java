package com.cashnest.ledger.service;

import com.cashnest.category.code.CategoryExceptionCode;
import com.cashnest.category.domain.Category;
import com.cashnest.category.repository.CategoryRepository;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.global.response.PageResponse;
import com.cashnest.ledger.code.LedgerExceptionCode;
import com.cashnest.ledger.domain.Ledger;
import com.cashnest.ledger.domain.Tag;
import com.cashnest.ledger.dto.LedgerRequest;
import com.cashnest.ledger.dto.LedgerResponse;
import com.cashnest.ledger.dto.LedgerSearchCondition;
import com.cashnest.ledger.repository.LedgerQueryRepository;
import com.cashnest.ledger.repository.LedgerRepository;
import com.cashnest.ledger.repository.TagRepository;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LedgerService {

    private static final String CATEGORY_FK = "fk_ledgers_category";

    private final LedgerRepository ledgerRepository;
    private final LedgerQueryRepository ledgerQueryRepository;
    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;
    private final TagCreator tagCreator;

    public LedgerService(LedgerRepository ledgerRepository, LedgerQueryRepository ledgerQueryRepository,
                         CategoryRepository categoryRepository, TagRepository tagRepository, TagCreator tagCreator) {
        this.ledgerRepository = ledgerRepository;
        this.ledgerQueryRepository = ledgerQueryRepository;
        this.categoryRepository = categoryRepository;
        this.tagRepository = tagRepository;
        this.tagCreator = tagCreator;
    }

    /**
     * 거래를 등록한다. 요청의 태그 이름이 내 태그에 없으면 새로 만들어 붙인다.
     *
     * @throws ApplicationException {@code CATEGORY_NOT_FOUND}: 카테고리가 없거나 다른 회원의 카테고리일 때(처리 중 삭제 포함),
     *         {@code LEDGER_CATEGORY_TYPE_MISMATCH}: 거래 유형과 카테고리 유형이 다를 때
     */
    @Transactional
    public LedgerResponse create(Long userId, LedgerRequest request) {
        Category category = findCategory(userId, request);
        Ledger ledger = request.toEntity(userId, category);
        // the INSERT runs at save (identity id), so the category foreign key is checked inside this call
        flushLedgers(() -> ledgerRepository.saveAndFlush(ledger));
        ledger.replaceTags(resolveTags(userId, request.tags()));
        return LedgerResponse.from(ledger);
    }

    /**
     * 회원의 거래 1건을 조회한다.
     *
     * @throws ApplicationException {@code LEDGER_NOT_FOUND}: 거래가 없거나 다른 회원의 거래일 때
     */
    public LedgerResponse get(Long userId, Long id) {
        return LedgerResponse.from(findOwned(userId, id));
    }

    /** 회원의 거래를 조건을 모두 만족하는 것만 페이지로 조회한다. 다른 회원의 카테고리·태그 id를 주면 결과가 없다. */
    public PageResponse<LedgerResponse> search(Long userId, LedgerSearchCondition condition) {
        Page<Ledger> page = ledgerQueryRepository.search(userId, condition, condition.toPageable());
        return PageResponse.from(page.map(LedgerResponse::from));
    }

    /**
     * 거래를 요청 내용으로 전체 교체하고 태그 연결을 다시 맞춘다. 동시에 수정하면 마지막 저장이 남는다.
     *
     * @throws ApplicationException {@code LEDGER_NOT_FOUND}: 거래가 없거나 다른 회원의 거래일 때,
     *         {@code CATEGORY_NOT_FOUND}: 카테고리가 없거나 다른 회원의 카테고리일 때(처리 중 삭제 포함),
     *         {@code LEDGER_CATEGORY_TYPE_MISMATCH}: 거래 유형과 카테고리 유형이 다를 때
     */
    @Transactional
    public LedgerResponse update(Long userId, Long id, LedgerRequest request) {
        Ledger ledger = findOwned(userId, id);
        Category category = findCategory(userId, request);
        ledger.update(request.toUpdate(category));
        // flush before the tags are created: a category deleted meanwhile must not leave new tags behind
        flushLedgers(ledgerRepository::flush);
        ledger.replaceTags(resolveTags(userId, request.tags()));
        return LedgerResponse.from(ledger);
    }

    /**
     * 거래를 삭제한다. 태그 연결도 함께 삭제되며 태그 자체는 남는다.
     *
     * @throws ApplicationException {@code LEDGER_NOT_FOUND}: 거래가 없거나 다른 회원의 거래일 때
     */
    @Transactional
    public void delete(Long userId, Long id) {
        ledgerRepository.delete(findOwned(userId, id));
    }

    private Ledger findOwned(Long userId, Long id) {
        return ledgerQueryRepository.findOwnedWithDetails(userId, id)
                .orElseThrow(() -> new ApplicationException(LedgerExceptionCode.LEDGER_NOT_FOUND));
    }

    private Category findCategory(Long userId, LedgerRequest request) {
        Category category = categoryRepository.findByIdAndUserId(request.categoryId(), userId)
                .orElseThrow(() -> new ApplicationException(CategoryExceptionCode.CATEGORY_NOT_FOUND));
        if (category.getType() != request.type()) {
            throw new ApplicationException(LedgerExceptionCode.LEDGER_CATEGORY_TYPE_MISMATCH);
        }
        return category;
    }

    // The category may have been deleted after it was found; only the foreign key notices it.
    private void flushLedgers(Runnable write) {
        try {
            write.run();
        } catch (DataIntegrityViolationException e) {
            if (isViolationOf(e, CATEGORY_FK)) {
                throw new ApplicationException(CategoryExceptionCode.CATEGORY_NOT_FOUND, e);
            }
            throw e;
        }
    }

    private List<Tag> resolveTags(Long userId, List<String> names) {
        List<Tag> tags = new ArrayList<>();
        for (String name : names) {
            Tag tag = tagRepository.findByUserIdAndNameIgnoreCase(userId, name).orElse(null);
            if (tag == null) {
                tagCreator.createIfAbsent(userId, name);
                tag = tagRepository.findByUserIdAndNameIgnoreCase(userId, name).orElseThrow();
            }
            tags.add(tag);
        }
        return tags;
    }

    private boolean isViolationOf(Throwable error, String constraintName) {
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof ConstraintViolationException cve && constraintName.equalsIgnoreCase(cve.getConstraintName())) {
                return true;
            }
        }
        return false;
    }
}
