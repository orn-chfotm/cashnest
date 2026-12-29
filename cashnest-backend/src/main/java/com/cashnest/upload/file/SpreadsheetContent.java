package com.cashnest.upload.file;

import com.cashnest.upload.domain.UploadSourceType;
import java.util.List;

/** 다른 양식의 엑셀·CSV에서 읽은, 비어 있지 않은 행 전체(제목 줄, 머리글 포함). */
public record SpreadsheetContent(List<SheetRow> rows) implements UploadContent {

    public SpreadsheetContent {
        rows = List.copyOf(rows);
    }

    @Override
    public UploadSourceType sourceType() {
        return UploadSourceType.SPREADSHEET;
    }
}
