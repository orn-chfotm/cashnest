package com.cashnest.ledger.service;

import com.cashnest.category.domain.Category;
import com.cashnest.category.service.CategoryUsageHandler;
import com.cashnest.ledger.repository.LedgerQueryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class LedgerCategoryUsageHandler implements CategoryUsageHandler {

    private final LedgerQueryRepository ledgerQueryRepository;

    public LedgerCategoryUsageHandler(LedgerQueryRepository ledgerQueryRepository) {
        this.ledgerQueryRepository = ledgerQueryRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public long countLedgers(Long userId, Long categoryId) {
        return ledgerQueryRepository.countByCategory(userId, categoryId);
    }

    @Override
    public long moveLedgers(Long userId, Long fromCategoryId, Category toCategory) {
        return ledgerQueryRepository.moveToCategory(userId, fromCategoryId, toCategory);
    }

    @Override
    public long deleteLedgers(Long userId, Long categoryId) {
        ledgerQueryRepository.deleteTagLinksByCategory(userId, categoryId);
        return ledgerQueryRepository.deleteByCategory(userId, categoryId);
    }
}
