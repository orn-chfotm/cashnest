package com.cashnest.upload.service;

import com.cashnest.upload.dto.UploadSaveRequest;
import com.cashnest.upload.dto.UploadSaveResponse;
import org.springframework.stereotype.Service;

/** 확인을 마친 업로드를 거래로 저장한다. */
@Service
public class UploadSaveService {

    /** 요청의 거래를 모두 저장하고 업로드를 지운다. */
    public UploadSaveResponse save(Long userId, Long uploadId, UploadSaveRequest request) {
        // TODO: 구현 단계에서 채운다
        throw new UnsupportedOperationException("not implemented");
    }
}
