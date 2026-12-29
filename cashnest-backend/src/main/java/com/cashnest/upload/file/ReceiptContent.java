package com.cashnest.upload.file;

import com.cashnest.upload.domain.UploadSourceType;

/** 줄이고 JPEG로 다시 저장한 영수증 사진. */
public record ReceiptContent(byte[] jpeg) implements UploadContent {

    @Override
    public UploadSourceType sourceType() {
        return UploadSourceType.RECEIPT;
    }
}
