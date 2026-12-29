package com.cashnest.upload.service;

import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.domain.UploadFailureCode;
import java.util.List;

/** 뒤에서 처리한 결과. */
public sealed interface UploadResult {

    record Completed(List<UploadCandidate> candidates, DuplicateCheck duplicateCheck) implements UploadResult {
    }

    /** COLUMNS_NOT_RECOGNIZED에 쓴다. */
    record Failed(UploadFailureCode failureCode) implements UploadResult {
    }

    /** 더 진행할 필요가 없어 멈춤. */
    record Stopped() implements UploadResult {
    }
}
