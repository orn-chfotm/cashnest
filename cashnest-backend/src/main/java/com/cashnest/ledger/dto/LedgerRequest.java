package com.cashnest.ledger.dto;

import com.cashnest.category.domain.Category;
import com.cashnest.category.domain.CategoryType;
import com.cashnest.ledger.domain.Ledger;
import com.cashnest.ledger.domain.LedgerUpdate;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.text.Normalizer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Body of POST and PUT /api/ledgers. */
public record LedgerRequest(
        @NotNull(message = "거래 유형을 선택해주세요.")
        CategoryType type,

        @NotNull(message = "카테고리를 선택해주세요.")
        Long categoryId,

        @NotNull(message = "금액을 입력해주세요.")
        @Min(value = 1, message = "금액은 0원보다 커야 합니다.")
        @Max(value = 10_000_000_000L, message = "금액은 100억 원 이하로 입력해주세요.")
        Long amount,

        @NotNull(message = "거래일을 입력해주세요.")
        LocalDate ledgerDate,

        @Size(max = 200, message = "메모는 {max}자 이하로 입력해주세요.")
        String memo,

        @Size(max = 30, message = "결제수단은 {max}자 이하로 입력해주세요.")
        String paymentMethod,

        @Size(max = 10, message = "태그는 {max}개까지 입력할 수 있습니다.")
        List<
                @NotBlank(message = "태그를 입력해주세요.")
                @Size(max = 20, message = "태그는 {max}자 이하로 입력해주세요.")
                @Pattern(regexp = "^[가-힣A-Za-z0-9]*$", message = "태그는 한글, 영문, 숫자만 입력할 수 있습니다.")
                String> tags
) {
    private static final LocalDate MIN_DATE = LocalDate.of(2000, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(2099, 12, 31);

    public LedgerRequest {
        memo = blankToNull(memo);
        paymentMethod = blankToNull(paymentMethod);
        tags = normalize(tags);
    }

    @AssertTrue(message = "거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.")
    public boolean isLedgerDateInRange() {
        return ledgerDate == null || (!ledgerDate.isBefore(MIN_DATE) && !ledgerDate.isAfter(MAX_DATE));
    }

    public LedgerUpdate toUpdate(Category category) {
        return new LedgerUpdate(category, type, amount, ledgerDate, memo, paymentMethod);
    }

    public Ledger toEntity(Long userId, Category category) {
        return Ledger.create(userId, toUpdate(category));
    }

    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }

    // NFC, no surrounding spaces, and the first spelling of names that differ only in letter case.
    private static List<String> normalize(List<String> names) {
        if (names == null) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String name : names) {
            if (name == null) {
                result.add(null);
                continue;
            }
            String normalized = Normalizer.normalize(name, Normalizer.Form.NFC).strip();
            if (seen.add(normalized.toLowerCase(Locale.ROOT))) {
                result.add(normalized);
            }
        }
        return result;
    }
}
