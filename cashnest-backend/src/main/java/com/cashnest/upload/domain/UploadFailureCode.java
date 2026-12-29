package com.cashnest.upload.domain;

/** 업로드 처리가 실패한 이유. */
public enum UploadFailureCode {
    AI_UNAVAILABLE,
    COLUMNS_NOT_RECOGNIZED,
    SERVER_STOPPED,
    PROCESSING_ERROR
}
