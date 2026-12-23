package com.cashnest.ledger.repository;

import com.cashnest.category.domain.Category;
import com.cashnest.ledger.domain.Ledger;
import com.cashnest.ledger.dto.LedgerSearchCondition;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface LedgerQueryRepository {

    /** 사용자의 거래를 카테고리, 태그 연결, 태그와 함께 한 번에 읽는다(태그마다 쿼리를 보내지 않는다). */
    Optional<Ledger> findOwnedWithDetails(Long userId, Long id);

    /** 사용자의 거래 중 그 카테고리를 쓰는 거래 수. */
    long countByCategory(Long userId, Long categoryId);

    /** 일괄 수정이다. auditing이 동작하지 않으므로 updated_at도 함께 채운다. */
    long moveToCategory(Long userId, Long fromCategoryId, Category toCategory);

    /** 그 카테고리를 쓰는 사용자의 거래에 붙은 태그 연결을 일괄 삭제한다. 삭제한 연결 수를 반환한다. */
    long deleteTagLinksByCategory(Long userId, Long categoryId);

    /** 그 카테고리를 쓰는 사용자의 거래를 일괄 삭제한다. 태그 연결은 먼저 지워야 한다. 삭제한 거래 수를 반환한다. */
    long deleteByCategory(Long userId, Long categoryId);

    /**
     * 사용자의 거래 중 조건을 모두 만족하는 것을 한 페이지로 조회하며 카테고리, 태그 연결, 태그를 함께 읽는다.
     * pageable의 정렬(ledgerDate 또는 amount) 뒤에 id 내림차순이 붙는다.
     */
    Page<Ledger> search(Long userId, LedgerSearchCondition condition, Pageable pageable);
}
