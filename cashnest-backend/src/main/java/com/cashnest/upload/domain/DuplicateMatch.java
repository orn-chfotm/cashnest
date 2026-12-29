package com.cashnest.upload.domain;

import com.cashnest.category.domain.CategoryType;
import java.time.LocalDate;

/** 후보와 비슷한 거래 한 건. */
public record DuplicateMatch(DuplicateSource source, Integer rowNumber, LocalDate ledgerDate, CategoryType type,
        long amount, String memo, String categoryName) {
}
