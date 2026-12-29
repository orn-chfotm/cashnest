package com.cashnest.upload.file;

import com.cashnest.upload.domain.UploadSourceType;
import java.util.List;

/** 제공 템플릿 양식의 엑셀·CSV에서 읽은 행. */
public record TemplateContent(List<TemplateRow> rows) implements UploadContent {

    public TemplateContent {
        rows = List.copyOf(rows);
    }

    @Override
    public UploadSourceType sourceType() {
        return UploadSourceType.TEMPLATE;
    }
}
