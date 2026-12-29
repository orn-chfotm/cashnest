package com.cashnest.upload.file;

import com.cashnest.category.domain.CategoryType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** 템플릿의 행을 거래 값으로 바꾸고 거래 입력 규칙 위반을 모은다. */
final class TemplateRowMapper {

    private static final List<String> HEADER = List.of("날짜", "유형", "금액", "카테고리", "메모", "결제수단");

    private TemplateRowMapper() {
    }

    // 뒤쪽의 빈 칸(CSV의 남는 쉼표)은 무시한다
    static boolean isTemplateHeader(SheetRow row) {
        List<String> names = new ArrayList<>(row.cells().stream().map(String::strip).toList());
        while (!names.isEmpty() && names.getLast().isEmpty()) {
            names.removeLast();
        }
        return HEADER.equals(names);
    }

    static TemplateRow map(SheetRow row) {
        List<RowError> errors = new ArrayList<>();
        LocalDate ledgerDate = LedgerValueReader.date(cell(row, 0), errors);
        CategoryType type = type(cell(row, 1), errors);
        Long amount = LedgerValueReader.amount(cell(row, 2), errors);
        String categoryName = cell(row, 3);
        if (categoryName.isEmpty()) {
            errors.add(new RowError("categoryId", "카테고리를 선택해주세요."));
        }
        String memo = LedgerValueReader.memo(cell(row, 4), errors);
        String paymentMethod = LedgerValueReader.paymentMethod(cell(row, 5), errors);
        return new TemplateRow(row.rowNumber(), type, ledgerDate, amount,
                categoryName.isEmpty() ? null : categoryName, memo, paymentMethod, errors);
    }

    private static String cell(SheetRow row, int index) {
        return index < row.cells().size() ? row.cells().get(index).strip() : "";
    }

    private static CategoryType type(String value, List<RowError> errors) {
        switch (value) {
            case "수입":
                return CategoryType.INCOME;
            case "지출":
                return CategoryType.EXPENSE;
            default:
                errors.add(new RowError("type", value.isEmpty() ? "거래 유형을 선택해주세요."
                        : LedgerValueReader.unreadable(value, "거래 유형으로")));
                return null;
        }
    }
}
