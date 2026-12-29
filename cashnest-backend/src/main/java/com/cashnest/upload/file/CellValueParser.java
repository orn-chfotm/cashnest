package com.cashnest.upload.file;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 셀 문자열을 거래 값으로 읽는다. 읽을 수 없으면 빈 값. 거래 입력 범위 검사는 하지 않는다. */
public final class CellValueParser {

    // 2026-12-01, 2026.12.01, 2026/12/01, 20261201. 뒤의 시각은 버린다
    private static final Pattern DATE = Pattern.compile(
            "(\\d{4})([-./]?)(\\d{2})\\2(\\d{2})(?:[ T]\\d{1,2}:?\\d{2}(?::?\\d{2}(?:\\.\\d+)?)?)?");

    // 천 단위 쉼표와 앞뒤의 원·₩를 허용한다
    private static final Pattern AMOUNT = Pattern.compile(
            "([+-]?)[원₩]?\\s*([+-]?)(\\d{1,3}(?:,\\d{3})+|\\d+)\\s*[원₩]?");

    private CellValueParser() {
    }

    public static Optional<LocalDate> parseDate(String value) {
        Matcher matcher = DATE.matcher(value.strip());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        try {
            return Optional.of(LocalDate.of(Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(3)),
                    Integer.parseInt(matcher.group(4))));
        } catch (DateTimeException e) {
            return Optional.empty();
        }
    }

    /** 부호를 유지한다. 소수와 {@code long} 범위 밖은 빈 값. */
    public static Optional<Long> parseAmount(String value) {
        Matcher matcher = AMOUNT.matcher(value.strip());
        if (!matcher.matches()) {
            return Optional.empty();
        }
        String sign = matcher.group(1) + matcher.group(2);
        try {
            // 부호가 둘이면 parseLong이 거절한다
            return Optional.of(Long.parseLong(sign + matcher.group(3).replace(",", "")));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
