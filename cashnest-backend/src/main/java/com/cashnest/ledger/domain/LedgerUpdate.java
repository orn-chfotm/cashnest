package com.cashnest.ledger.domain;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryType;
import java.time.LocalDate;

/** 거래를 만들거나 바꿀 때 한 번에 넘기는 값. 요청 DTO와 달리 카테고리를 찾아 확인한 뒤의 Entity를 가진다. */
public record LedgerUpdate(Category category, CategoryType type, long amount, LocalDate ledgerDate, String memo,
                           String paymentMethod) {
}
