package com.cashnest.upload.service;

import com.cashnest.upload.domain.UploadSourceType;

/**
 * 파일을 다 읽은 뒤의 접수 내용.
 * work가 null이면 AI가 필요 없어 바로 readyResult로 완성한다(예약 없음).
 * readyResult가 있고 work도 있으면(비교할 쌍이 있는 템플릿) 한도 초과나 자리 부족에서 거절하지 않고 readyResult로 완성한다.
 */
public record UploadDraft(String fileName, UploadSourceType sourceType, UploadResult.Completed readyResult,
        UploadWork work) {
}
