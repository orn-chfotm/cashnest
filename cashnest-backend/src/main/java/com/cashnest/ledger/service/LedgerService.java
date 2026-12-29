package com.cashnest.ledger.service;

import com.cashnest.category.code.CategoryExceptionCode;
import com.cashnest.category.domain.Category;
import com.cashnest.category.repository.CategoryRepository;
import com.cashnest.global.error.code.ExceptionCode;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.global.response.FailResponse;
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
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class LedgerService {

    private static final String CATEGORY_FK = "fk_ledgers_category";

    private final LedgerRepository ledgerRepository;
    private final LedgerQueryRepository ledgerQueryRepository;
    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;
    private final TagCreator tagCreator;

    /**
     * 거래를 등록한다. 요청의 태그 이름이 내 태그에 없으면 새로 만들어 붙인다.
     *
     * @throws ApplicationException {@code CATEGORY_NOT_FOUND}: 카테고리가 없거나 다른 사용자의 카테고리일 때(처리 중 삭제 포함),
     *         {@code LEDGER_CATEGORY_TYPE_MISMATCH}: 거래 유형과 카테고리 유형이 다를 때
     */
    @Transactional
    public LedgerResponse create(Long userId, LedgerRequest request) {
        Category category = findCategory(userId, request);
        Ledger ledger = request.toEntity(userId, category);
        // INSERT가 save에서 실행되므로(identity id) 카테고리 외래 키 검사가 이 호출 안에서 일어난다
        flushLedgers(() -> ledgerRepository.saveAndFlush(ledger));
        ledger.replaceTags(resolveTags(userId, request.tags()));
        return LedgerResponse.from(ledger);
    }

    /**
     * 여러 거래를 한 번에 등록하고 등록한 수를 돌려준다. 태그는 다루지 않는다. 하나라도 저장할 수 없으면 아무것도 저장하지
     * 않는다. 카테고리 오류의 details는 잘못된 행을 모두 {@code items[<위치>].categoryId}로 가리킨다.
     *
     * @param requests 값 검증을 마친 요청
     * @throws ApplicationException {@code CATEGORY_NOT_FOUND}: 카테고리가 없거나 다른 사용자의 카테고리일 때(처리 중 삭제는
     *         details가 비어 있다), {@code LEDGER_CATEGORY_TYPE_MISMATCH}: 거래 유형과 카테고리 유형이 다를 때
     */
    @Transactional
    public int createAll(Long userId, List<LedgerRequest> requests) {
        // 행마다 조회하지 않도록 요청의 카테고리를 한 번에 읽는다
        Set<Long> categoryIds = requests.stream().map(LedgerRequest::categoryId).collect(Collectors.toSet());
        Map<Long, Category> categories = categoryRepository.findAllByIdInAndUserId(categoryIds, userId).stream()
                .collect(Collectors.toMap(Category::getId, Function.identity()));
        rejectRows(requests, request -> !categories.containsKey(request.categoryId()),
                CategoryExceptionCode.CATEGORY_NOT_FOUND);
        rejectRows(requests, request -> categories.get(request.categoryId()).getType() != request.type(),
                LedgerExceptionCode.LEDGER_CATEGORY_TYPE_MISMATCH);
        List<Ledger> ledgers = requests.stream()
                .map(request -> request.toEntity(userId, categories.get(request.categoryId())))
                .toList();
        flushLedgers(() -> ledgerRepository.saveAllAndFlush(ledgers));
        return ledgers.size();
    }

    /**
     * 사용자의 거래 1건을 조회한다.
     *
     * @throws ApplicationException {@code LEDGER_NOT_FOUND}: 거래가 없거나 다른 사용자의 거래일 때
     */
    public LedgerResponse get(Long userId, Long id) {
        return LedgerResponse.from(findOwned(userId, id));
    }

    /** 사용자의 거래를 조건을 모두 만족하는 것만 페이지로 조회한다. 다른 사용자의 카테고리·태그 id를 주면 결과가 없다. */
    public PageResponse<LedgerResponse> search(Long userId, LedgerSearchCondition condition) {
        Page<Ledger> page = ledgerQueryRepository.search(userId, condition, condition.toPageable());
        return PageResponse.from(page.map(LedgerResponse::from));
    }

    /**
     * 거래를 요청 내용으로 전체 교체하고 태그 연결을 다시 맞춘다. 동시에 수정하면 마지막 저장이 남는다.
     *
     * @throws ApplicationException {@code LEDGER_NOT_FOUND}: 거래가 없거나 다른 사용자의 거래일 때,
     *         {@code CATEGORY_NOT_FOUND}: 카테고리가 없거나 다른 사용자의 카테고리일 때(처리 중 삭제 포함),
     *         {@code LEDGER_CATEGORY_TYPE_MISMATCH}: 거래 유형과 카테고리 유형이 다를 때
     */
    @Transactional
    public LedgerResponse update(Long userId, Long id, LedgerRequest request) {
        Ledger ledger = findOwned(userId, id);
        Category category = findCategory(userId, request);
        ledger.update(request.toUpdate(category));
        // 태그를 만들기 전에 flush한다. 그 사이 카테고리가 삭제돼도 새 태그가 남으면 안 된다
        flushLedgers(ledgerRepository::flush);
        ledger.replaceTags(resolveTags(userId, request.tags()));
        return LedgerResponse.from(ledger);
    }

    /**
     * 거래를 삭제한다. 태그 연결도 함께 삭제되며 태그 자체는 남는다.
     *
     * @throws ApplicationException {@code LEDGER_NOT_FOUND}: 거래가 없거나 다른 사용자의 거래일 때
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

    private void rejectRows(List<LedgerRequest> requests, Predicate<LedgerRequest> invalid, ExceptionCode code) {
        List<FailResponse.Detail> details = IntStream.range(0, requests.size())
                .filter(index -> invalid.test(requests.get(index)))
                .mapToObj(index -> new FailResponse.Detail("items[" + index + "].categoryId", code.getMessage()))
                .toList();
        if (!details.isEmpty()) {
            throw new ApplicationException(code, details);
        }
    }

    // 카테고리를 찾은 뒤 삭제됐을 수 있으며, 이는 외래 키만 알아챈다.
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
