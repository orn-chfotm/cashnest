package com.cashnest.upload.extract;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/**
 * 다른 양식의 열 뜻을 묻는 AI 호출의 응답. 열은 {@code A}, {@code B}, ... {@code AA} 같은 열 문자다. 없는 열은 null이다.
 *
 * @param headerRow 머리글의 행 번호
 * @param typeRule 유형을 정하는 기준. {@code TYPE_COLUMN}, {@code WITHDRAWAL_DEPOSIT}, {@code SIGN},
 *     {@code ALL_EXPENSE}, {@code UNKNOWN}
 * @param incomeValues {@code TYPE_COLUMN}에서 수입을 뜻하는 값
 * @param expenseValues {@code TYPE_COLUMN}에서 지출을 뜻하는 값
 * @param negativeType {@code SIGN}에서 음수가 뜻하는 유형({@code INCOME} 또는 {@code EXPENSE}). 양수는 반대다
 */
@JsonPropertyOrder({"headerRow", "dateColumn", "amountColumn", "typeColumn", "memoColumn", "paymentMethodColumn",
        "typeRule", "incomeValues", "expenseValues", "withdrawalColumn", "depositColumn", "negativeType"})
public record ColumnsAnswer(Integer headerRow,
                            @Schema(nullable = true) String dateColumn,
                            @Schema(nullable = true) String amountColumn,
                            @Schema(nullable = true) String typeColumn,
                            @Schema(nullable = true) String memoColumn,
                            @Schema(nullable = true) String paymentMethodColumn,
                            String typeRule,
                            @Schema(nullable = true) List<String> incomeValues,
                            @Schema(nullable = true) List<String> expenseValues,
                            @Schema(nullable = true) String withdrawalColumn,
                            @Schema(nullable = true) String depositColumn,
                            @Schema(nullable = true) String negativeType) {
}
