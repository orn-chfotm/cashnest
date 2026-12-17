package com.cashnest.ledger.repository;

import com.cashnest.ledger.domain.Ledger;
import java.util.Optional;

public interface LedgerQueryRepository {

    /** The member's ledger with its category, tag links and tags loaded together (no query per tag). */
    Optional<Ledger> findOwnedWithDetails(Long userId, Long id);
}
