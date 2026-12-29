package com.cashnest.upload.file;

import java.time.LocalDate;
import java.util.Optional;

/** 셀 문자열을 거래 값으로 읽는다. 읽을 수 없으면 빈 값. 거래 입력 범위 검사는 하지 않는다. */
public final class CellValueParser {

    private CellValueParser() {
    }

    // TODO 골격: 구현 단계에서 채운다
    public static Optional<LocalDate> parseDate(String value) {
        return Optional.empty();
    }

    /** 부호를 유지한다. 소수와 {@code long} 범위 밖은 빈 값. */
    public static Optional<Long> parseAmount(String value) {
        return Optional.empty();
    }
}
