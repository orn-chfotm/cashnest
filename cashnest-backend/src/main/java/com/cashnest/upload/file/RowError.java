package com.cashnest.upload.file;

/** 행의 오류 하나. {@code field}는 후보의 필드 이름이다. */
public record RowError(String field, String reason) {
}
