package com.cashnest.upload.file;

/** 텍스트 파일의 한 줄. {@code lineNumber}는 빈 줄을 포함해 1부터 센 번호다. */
public record TextLine(int lineNumber, String text) {
}
