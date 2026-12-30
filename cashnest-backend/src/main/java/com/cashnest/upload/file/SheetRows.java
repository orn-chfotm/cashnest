package com.cashnest.upload.file;

import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.code.UploadExceptionCode;
import java.util.ArrayList;
import java.util.List;

/** 비어 있지 않은 행을 모은다. 머리글 1행을 뺀 수가 1,000을 넘는 순간 거절해 나머지를 읽지 않게 한다. */
final class SheetRows {

    private static final int MAX_ROWS = 1 + 1000;

    /** 값이 있는 칸은 이 열 수 안에 있어야 한다. */
    static final int MAX_COLUMNS = 100;

    private final List<SheetRow> rows = new ArrayList<>();

    /** @param keepBlank 값이 모두 비어 있어도 행으로 센다 */
    void add(int rowNumber, List<String> cells, boolean keepBlank) {
        if (!keepBlank && cells.stream().allMatch(String::isBlank)) {
            return;
        }
        if (rows.size() == MAX_ROWS) {
            throw new ApplicationException(UploadExceptionCode.UPLOAD_ROW_LIMIT_EXCEEDED);
        }
        rows.add(new SheetRow(rowNumber, cells));
    }

    List<SheetRow> toList() {
        return rows;
    }
}
