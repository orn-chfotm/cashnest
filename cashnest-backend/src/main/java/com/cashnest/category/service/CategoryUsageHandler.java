package com.cashnest.category.service;

import com.cashnest.category.domain.Category;

/** 카테고리 삭제 흐름이 카테고리를 쓰는 domain에 요구하는 동작(ledger가 구현한다). */
public interface CategoryUsageHandler {

    /** 사용자의 거래 중 그 카테고리를 쓰는 거래 수를 센다. */
    long countLedgers(Long userId, Long categoryId);

    /** 사용자의 거래 중 그 카테고리의 거래를 {@code toCategory}로 옮기고 옮긴 건수를 반환한다. */
    long moveLedgers(Long userId, Long fromCategoryId, Category toCategory);

    /** 사용자의 거래 중 그 카테고리의 거래를 태그 연결과 함께 삭제하고 삭제한 건수를 반환한다. */
    long deleteLedgers(Long userId, Long categoryId);
}
