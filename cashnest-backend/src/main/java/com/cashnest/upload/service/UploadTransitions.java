package com.cashnest.upload.service;

import com.cashnest.upload.domain.UploadFailureCode;
import org.springframework.stereotype.Service;

/**
 * 업로드의 상태 변경(데이터 모델 §8 '상태 변경과 사용량'). 바뀐 행이 1개일 때만 true이고
 * 같은 트랜잭션에서 예약을 돌려준다.
 */
@Service
public class UploadTransitions {

    /** 처리 시작: QUEUED에서 PROCESSING으로. */
    public boolean start(Long uploadId) {
        return false;
    }

    /** 완성. 템플릿의 중복 확인 실패면 QUEUED에서도 바꾸고 예약을 돌려준다. */
    public boolean complete(Long uploadId, UploadResult.Completed result) {
        return false;
    }

    /** 처리 실패와 재시작 정리: 진행 중에서 FAILED로. */
    public boolean fail(Long uploadId, UploadFailureCode failureCode) {
        return false;
    }

    /** 사용자 취소: 진행 중인 내 업로드를 지운다. */
    public boolean cancel(Long userId, Long uploadId) {
        return false;
    }

    /** 대기 자리가 차서 접수를 되돌린다: QUEUED 행을 지운다. */
    public boolean revert(Long uploadId) {
        return false;
    }
}
