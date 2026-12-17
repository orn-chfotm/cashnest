package com.cashnest.ledger.dto;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryIcon;
import com.cashnest.category.domain.CategoryType;
import com.cashnest.ledger.domain.Ledger;
import com.cashnest.ledger.domain.LedgerTag;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

public record LedgerResponse(
        Long id,
        CategoryType type,
        long amount,
        LocalDate ledgerDate,
        Long categoryId,
        String categoryName,
        String categoryColor,
        CategoryIcon categoryIcon,
        String memo,
        String paymentMethod,
        List<TagResponse> tags
) {
    /** The one place that turns a ledger into a response. Tags are in Java String order of their names. */
    public static LedgerResponse from(Ledger ledger) {
        Category category = ledger.getCategory();
        List<TagResponse> tags = ledger.getTagLinks().stream()
                .map(LedgerTag::getTag)
                .map(TagResponse::from)
                .sorted(Comparator.comparing(TagResponse::name))
                .toList();
        return new LedgerResponse(ledger.getId(), ledger.getType(), ledger.getAmount(), ledger.getLedgerDate(),
                category.getId(), category.getName(), category.getColor(), category.getIcon(), ledger.getMemo(),
                ledger.getPaymentMethod(), tags);
    }
}
