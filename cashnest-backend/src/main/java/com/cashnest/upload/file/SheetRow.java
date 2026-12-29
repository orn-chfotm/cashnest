package com.cashnest.upload.file;

import java.util.List;

/**
 * 다른 양식의 한 행. 날짜 셀은 yyyy-MM-dd, 숫자 셀은 지수 표기 없는 문자열, 빈 셀은 {@code ""}다.
 */
public record SheetRow(int rowNumber, List<String> cells) {

    public SheetRow {
        cells = List.copyOf(cells);
    }
}
