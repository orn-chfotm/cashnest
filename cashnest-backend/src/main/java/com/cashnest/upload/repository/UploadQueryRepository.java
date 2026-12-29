package com.cashnest.upload.repository;

import com.cashnest.upload.domain.UploadStatus;
import java.time.Instant;
import java.util.Optional;

public interface UploadQueryRepository {

    /** 보관 기간이 남은 내 READY 업로드를 지우고 지운 행 수를 돌려준다. 호출자의 트랜잭션에 참여한다. */
    long deleteReady(Long userId, Long uploadId, Instant now);

    /** 내 업로드의 상태. 보관 기간이 지난 행은 없는 것이다. */
    Optional<UploadStatus> findStatus(Long userId, Long uploadId, Instant now);
}
