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

    @Transactional
    public LedgerResponse create(Long userId, LedgerRequest request) {
        Category category = findCategory(userId, request);
        Ledger ledger = request.toEntity(userId, category);
        // the INSERT runs at save (identity id), so the category foreign key is checked inside this call
        flushLedgers(() -> ledgerRepository.saveAndFlush(ledger));
        ledger.replaceTags(resolveTags(userId, request.tags()));
        return LedgerResponse.from(ledger);
    }

    public LedgerResponse get(Long userId, Long id) {
        return LedgerResponse.from(findOwned(userId, id));
    }

    public PageResponse<LedgerResponse> search(Long userId, LedgerSearchCondition condition) {
        Page<Ledger> page = ledgerQueryRepository.search(userId, condition, condition.toPageable());
        return PageResponse.from(page.map(LedgerResponse::from));
    }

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
