package com.cashnest.upload.file;

import java.util.List;
import org.springframework.stereotype.Component;

/** 파일의 형식·크기·내용을 확인하고 읽는다. 원본 바이트는 돌려주는 값에 남기지 않는다. */
@Component
public class UploadFileReader {

    // TODO 골격: 구현 단계에서 채운다
    public UploadContent read(String fileName, byte[] content) {
        return new TextContent(List.of());
    }
}
