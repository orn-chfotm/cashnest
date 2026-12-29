package com.cashnest.upload.file;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.function.LongUnaryOperator;

/**
 * 파일이나 AI가 준 문자열을 거래 값으로 읽고 거래 입력 규칙 위반을 {@code errors}에 더한다. 값은 앞뒤 공백이 없다고
 * 가정한다. 규칙을 어긴 값은 사용자가 고칠 수 있게 남긴다.
 */
public final class LedgerValueReader {

    public static final int MAX_MEMO = 200;
    public static final int MAX_PAYMENT_METHOD = 30;

    private static final LocalDate MIN_DATE = LocalDate.of(2000, 1, 1);
    private static final LocalDate MAX_DATE = LocalDate.of(2099, 12, 31);
    private static final long MAX_AMOUNT = 10_000_000_000L;
    // 규칙을 넘는 글자는 여기까지만 남긴다
    private static final int KEPT_LENGTH = 1000;

    private LedgerValueReader() {
    }

    /** 비었거나 읽을 수 없으면 null. */
    public static LocalDate date(String value, List<RowError> errors) {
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

    /** 부호를 유지한다. 비었거나 읽을 수 없으면 null. */
    public static Long amount(String value, List<RowError> errors) {
        return amount(value, LongUnaryOperator.identity(), errors);
    }

    /** 부호를 뗀 금액. 유형을 따로 정하는 다른 양식에서 쓴다. 비었거나 읽을 수 없으면 null. */
    public static Long unsignedAmount(String value, List<RowError> errors) {
        return amount(value, Math::abs, errors);
    }

    /** 200자를 넘으면 오류다. 비었으면 null. */
    public static String memo(String value, List<RowError> errors) {
        return text(value, "memo", MAX_MEMO, "메모는 200자 이하로 입력해주세요.", errors);
    }

    /** 30자를 넘으면 오류다. 비었으면 null. */
    public static String paymentMethod(String value, List<RowError> errors) {
        return text(value, "paymentMethod", MAX_PAYMENT_METHOD, "결제수단은 30자 이하로 입력해주세요.", errors);
    }

    /** 템플릿의 카테고리 이름이 내 카테고리에 없을 때의 오류 문구. {@code name}은 비어 있지 않아야 한다. */
    public static String unknownCategory(String name) {
        return quotedTopic(name) + " 내 카테고리에 없습니다.";
    }

    static String unreadable(String value, String target) {
        return quotedTopic(value) + " " + target + " 읽을 수 없습니다.";
    }

    private static String quotedTopic(String value) {
        String shown = cut(value);
        return "'" + shown + "'" + topicParticle(shown);
    }

    private static Long amount(String value, LongUnaryOperator sign, List<RowError> errors) {
        if (value.isEmpty()) {
            errors.add(new RowError("amount", "금액을 입력해주세요."));
            return null;
        }
        Optional<Long> parsed = CellValueParser.parseAmount(value);
        if (parsed.isEmpty()) {
            errors.add(new RowError("amount", unreadable(value, "금액으로")));
            return null;
        }
        long amount = sign.applyAsLong(parsed.get());
        if (amount <= 0) {
            errors.add(new RowError("amount", "금액은 0원보다 커야 합니다."));
        } else if (amount > MAX_AMOUNT) {
            errors.add(new RowError("amount", "금액은 100억 원 이하로 입력해주세요."));
        }
        return amount;
    }

    private static String text(String value, String field, int maxLength, String reason, List<RowError> errors) {
        if (value.length() > maxLength) {
            errors.add(new RowError(field, reason));
        }
        return value.isEmpty() ? null : cut(value);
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
