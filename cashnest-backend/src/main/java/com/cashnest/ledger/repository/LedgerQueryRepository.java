package com.cashnest.ledger.repository;

import com.cashnest.category.domain.Category;
import com.cashnest.ledger.domain.Ledger;
import com.cashnest.ledger.dto.LedgerSearchCondition;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface LedgerQueryRepository {

    /** The member's ledger with its category, tag links and tags loaded together (no query per tag). */
    Optional<Ledger> findOwnedWithDetails(Long userId, Long id);

    /** 회원의 거래 중 그 카테고리를 쓰는 거래 수. */
    long countByCategory(Long userId, Long categoryId);

    /** Bulk update; also sets updated_at because auditing does not run for it. */
    long moveToCategory(Long userId, Long fromCategoryId, Category toCategory);

    /** 그 카테고리를 쓰는 회원의 거래에 붙은 태그 연결을 일괄 삭제한다. 삭제한 연결 수를 반환한다. */
    long deleteTagLinksByCategory(Long userId, Long categoryId);

    /** 그 카테고리를 쓰는 회원의 거래를 일괄 삭제한다. 태그 연결은 먼저 지워야 한다. 삭제한 거래 수를 반환한다. */
    long deleteByCategory(Long userId, Long categoryId);

    /**
     * One page of the member's ledgers that satisfy every condition, with category, tag links and tags loaded.
     * The pageable's sort (ledgerDate or amount) is followed by id descending.
     */
    Page<Ledger> search(Long userId, LedgerSearchCondition condition, Pageable pageable);
}
