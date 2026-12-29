package com.cashnest.upload.service;

import com.cashnest.upload.dto.UploadResponse;
import org.springframework.stereotype.Service;

/** 업로드 접수. */
@Service
public class UploadIntakeService {

    /** 파일을 다 읽은 업로드를 접수한다. */
    public UploadResponse accept(Long userId, UploadDraft draft) {
        // 골격: 아무것도 저장하지 않는다
        return new UploadResponse(null, draft.fileName(), draft.sourceType(), null, null, null, null, null, null,
                null, null, null);
    }
}
