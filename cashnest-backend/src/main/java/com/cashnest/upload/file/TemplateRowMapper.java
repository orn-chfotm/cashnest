package com.cashnest.upload.file;

import com.cashnest.category.domain.CategoryType;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 템플릿의 행을 거래 값으로 바꾸고 거래 입력 규칙 위반을 모은다. */
final class TemplateRowMapper {

    private static final List<String> HEADER = List.of("날짜", "유형", "금액", "카테고리", "메모", "결제수단");

    private static final LocalDate MIN_DATE = LocalDate.of(2000, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(2099, 12, 31);
    private static final long MAX_AMOUNT = 10_000_000_000L;
    private static final int MAX_MEMO = 200;
    private static final int MAX_PAYMENT_METHOD = 30;
    // 규칙을 넘는 글자는 사용자가 고칠 수 있게 남기되 여기까지만 남긴다
    private static final int KEPT_LENGTH = 1000;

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
        LocalDate ledgerDate = ledgerDate(cell(row, 0), errors);
        CategoryType type = type(cell(row, 1), errors);
        Long amount = amount(cell(row, 2), errors);
        String categoryName = cell(row, 3);
        if (categoryName.isEmpty()) {
            errors.add(new RowError("categoryId", "카테고리를 선택해주세요."));
        }
        String memo = text(cell(row, 4), "memo", MAX_MEMO, "메모는 200자 이하로 입력해주세요.", errors);
        String paymentMethod = text(cell(row, 5), "paymentMethod", MAX_PAYMENT_METHOD,
                "결제수단은 30자 이하로 입력해주세요.", errors);
        return new TemplateRow(row.rowNumber(), type, ledgerDate, amount,
                categoryName.isEmpty() ? null : categoryName, memo, paymentMethod, errors);
    }

    private static String cell(SheetRow row, int index) {
        return index < row.cells().size() ? row.cells().get(index).strip() : "";
    }

    private static LocalDate ledgerDate(String value, List<RowError> errors) {
        if (value.isEmpty()) {
            errors.add(new RowError("ledgerDate", "거래일을 입력해주세요."));
            return null;
        }
        Optional<LocalDate> date = CellValueParser.parseDate(value);
        if (date.isEmpty()) {
            errors.add(new RowError("ledgerDate", unreadable(value, "날짜로")));
            return null;
        }
        if (date.get().isBefore(MIN_DATE) || date.get().isAfter(MAX_DATE)) {
            errors.add(new RowError("ledgerDate", "거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다."));
        }
        return date.get();
    }

    private static CategoryType type(String value, List<RowError> errors) {
        switch (value) {
            case "수입":
                return CategoryType.INCOME;
            case "지출":
                return CategoryType.EXPENSE;
            default:
                errors.add(new RowError("type",
                        value.isEmpty() ? "거래 유형을 선택해주세요." : unreadable(value, "거래 유형으로")));
                return null;
        }
    }

    private static Long amount(String value, List<RowError> errors) {
        if (value.isEmpty()) {
            errors.add(new RowError("amount", "금액을 입력해주세요."));
            return null;
        }
        Optional<Long> amount = CellValueParser.parseAmount(value);
        if (amount.isEmpty()) {
            errors.add(new RowError("amount", unreadable(value, "금액으로")));
            return null;
        }
        if (amount.get() <= 0) {
            errors.add(new RowError("amount", "금액은 0원보다 커야 합니다."));
        } else if (amount.get() > MAX_AMOUNT) {
            errors.add(new RowError("amount", "금액은 100억 원 이하로 입력해주세요."));
        }
        return amount.get();
    }

    private static String text(String value, String field, int maxLength, String reason, List<RowError> errors) {
        if (value.length() > maxLength) {
            errors.add(new RowError(field, reason));
        }
        return value.isEmpty() ? null : cut(value);
    }

    private static String unreadable(String value, String target) {
        String shown = cut(value);
        return "'" + shown + "'" + topicParticle(shown) + " " + target + " 읽을 수 없습니다.";
    }

    // 받침이 있으면 '은', 없으면 '는'. 숫자는 읽는 소리(영, 일, 삼, 육, 칠, 팔)를 따른다
    private static String topicParticle(String value) {
        char last = value.charAt(value.length() - 1);
        boolean batchim = last >= '가' && last <= '힣' ? (last - '가') % 28 != 0 : "013678".indexOf(last) >= 0;
        return batchim ? "은" : "는";
    }

    private static String cut(String value) {
        return value.length() > KEPT_LENGTH ? value.substring(0, KEPT_LENGTH) : value;
    }
}
