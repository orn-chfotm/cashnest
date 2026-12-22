package com.cashnest.ledger.dto;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryIcon;
import com.cashnest.category.domain.CategoryType;
import com.cashnest.ledger.domain.Ledger;
import com.cashnest.ledger.domain.LedgerTag;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/** 거래 1건의 응답. POST·GET·PUT /api/ledgers와 GET /api/ledgers 목록의 항목이 같은 형태다. */
public record LedgerResponse(
        @Schema(example = "10")
        Long id,

        @Schema(example = "EXPENSE")
        CategoryType type,

        @Schema(description = "금액(원)", example = "12000")
        long amount,

        @Schema(description = "거래일(yyyy-MM-dd)", example = "2026-12-01")
        LocalDate ledgerDate,

        @Schema(example = "1")
        Long categoryId,

        @Schema(example = "식비")
        String categoryName,

        @Schema(description = "카테고리 색상(#RRGGBB)", example = "#F97316")
        String categoryColor,

        @Schema(example = "UTENSILS")
        CategoryIcon categoryIcon,

        @Schema(description = "메모. 없으면 null이다.", example = "점심")
        String memo,

        @Schema(description = "결제수단. 없으면 null이다.", example = "카드")
        String paymentMethod,

        @Schema(description = "태그 목록. 없으면 빈 목록이며 이름 오름차순이다.")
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
