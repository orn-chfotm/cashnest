package com.cashnest.upload.extract;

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
public record ColumnsAnswer(Integer headerRow, String dateColumn, String amountColumn, String typeColumn,
                            String memoColumn, String paymentMethodColumn, String typeRule, List<String> incomeValues,
                            List<String> expenseValues, String withdrawalColumn, String depositColumn,
                            String negativeType) {
}
