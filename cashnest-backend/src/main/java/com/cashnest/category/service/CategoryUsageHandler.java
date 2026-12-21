package com.cashnest.category.service;

import com.cashnest.category.domain.Category;

/** What the category delete flow needs from the domain that uses categories (ledger implements it). */
public interface CategoryUsageHandler {

    long countLedgers(Long userId, Long categoryId);

    /** Moves the member's ledgers of the category to {@code toCategory}; returns the moved count. */
    long moveLedgers(Long userId, Long fromCategoryId, Category toCategory);

    /** Deletes the member's ledgers of the category together with their tag links; returns the deleted count. */
    long deleteLedgers(Long userId, Long categoryId);
}
