package com.cashnest.upload.file;

import com.cashnest.category.domain.CategoryType;
import java.time.LocalDate;
import java.util.List;

/** 템플릿의 한 행. 읽지 못한 값은 null이고 이유는 {@code errors}에 있다. */
public record TemplateRow(int rowNumber, CategoryType type, LocalDate ledgerDate, Long amount, String categoryName,
        String memo, String paymentMethod, List<RowError> errors) {

    public TemplateRow {
        errors = List.copyOf(errors);
    }
}
