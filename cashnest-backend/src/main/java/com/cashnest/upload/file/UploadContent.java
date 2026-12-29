package com.cashnest.upload.file;

import com.cashnest.upload.domain.UploadSourceType;

/** 파일에서 읽어 낸 내용. 원본 바이트는 담지 않는다. */
public sealed interface UploadContent permits TemplateContent, SpreadsheetContent, ReceiptContent, TextContent {

    UploadSourceType sourceType();
}
