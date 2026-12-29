package com.cashnest.upload.file;

import com.cashnest.upload.domain.UploadSourceType;
import java.util.List;

/** 텍스트 파일에서 읽은 줄(빈 줄 제외). */
public record TextContent(List<TextLine> lines) implements UploadContent {

    public TextContent {
        lines = List.copyOf(lines);
    }

    @Override
    public UploadSourceType sourceType() {
        return UploadSourceType.TEXT;
    }
}
