package com.cashnest.ledger.service;

import com.cashnest.category.domain.Category;
import com.cashnest.category.service.CategoryUsageHandler;
import com.cashnest.ledger.repository.LedgerQueryRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class LedgerCategoryUsageHandler implements CategoryUsageHandler {

    private final LedgerQueryRepository ledgerQueryRepository;

    private final EntityManager entityManager;

    public LedgerCategoryUsageHandler(LedgerQueryRepository ledgerQueryRepository,
                                      EntityManager entityManager) {
        this.ledgerQueryRepository = ledgerQueryRepository;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional(readOnly = true)
    public long countLedgers(Long userId, Long categoryId) {
        return ledgerQueryRepository.countByCategory(userId, categoryId);
    }

    @Override
    public long moveLedgers(Long userId, Long fromCategoryId, Category toCategory) {
        entityManager.flush();
        long moved = ledgerQueryRepository.moveToCategory(userId, fromCategoryId, toCategory);
        entityManager.clear();
        return moved;
    }

    @Override
    public long deleteLedgers(Long userId, Long categoryId) {
        entityManager.flush();
        ledgerQueryRepository.deleteTagLinksByCategory(userId, categoryId);
        long deleted = ledgerQueryRepository.deleteByCategory(userId, categoryId);
        entityManager.clear();
        return deleted;
    }
}
