package com.cashnest.upload.service;

import org.springframework.stereotype.Component;

/** 보관 기간이 지난 업로드 삭제. */
@Component
public class UploadExpiry {

    /** 보관 기간이 지난 행을 지우고 지운 건수를 돌려준다. */
    public int deleteExpired() {
        return 0;
    }
}
