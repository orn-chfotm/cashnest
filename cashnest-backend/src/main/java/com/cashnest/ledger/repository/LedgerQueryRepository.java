package com.cashnest.ledger.repository;

import com.cashnest.ledger.domain.Ledger;
import com.cashnest.ledger.dto.LedgerSearchCondition;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface LedgerQueryRepository {

    /** The member's ledger with its category, tag links and tags loaded together (no query per tag). */
    Optional<Ledger> findOwnedWithDetails(Long userId, Long id);

    /**
     * One page of the member's ledgers that satisfy every condition, with category, tag links and tags loaded.
     * The pageable's sort (ledgerDate or amount) is followed by id descending.
     */
    Page<Ledger> search(Long userId, LedgerSearchCondition condition, Pageable pageable);
}
