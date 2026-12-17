package com.cashnest.ledger.domain;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryType;
import java.time.LocalDate;

public record LedgerUpdate(Category category, CategoryType type, long amount, LocalDate ledgerDate, String memo,
                           String paymentMethod) {
}
