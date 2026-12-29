package com.cashnest.upload.domain;

/** 업로드의 상태. */
public enum UploadStatus {
    QUEUED,
    PROCESSING,
    READY,
    FAILED
}
