package com.cashnest.upload.repository;

import com.cashnest.upload.domain.Upload;
import com.cashnest.upload.domain.UploadFailureCode;
import com.cashnest.upload.domain.UploadStatus;
import com.cashnest.upload.dto.UploadReadyValues;
import com.cashnest.upload.dto.UploadReservation;
import com.cashnest.upload.dto.UploadResponse;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * 업로드의 QueryDSL 쿼리. {@code now}를 받는 조회·삭제는 보관 기간이 지난 행({@code expires_at <= now})을 없는 것으로
 * 본다. 상태를 바꾸는 벌크 연산은 updated_at을 함께 바꾸고 전후로 영속성 컨텍스트를 flush/clear하며, 바뀐 행 수를
 * 돌려준다.
 */
public interface UploadQueryRepository {

    /** 보관 기간이 남은 내 READY 업로드를 지우고 지운 행 수를 돌려준다. 호출자의 트랜잭션에 참여한다. */
    long deleteReady(Long userId, Long uploadId, Instant now);

    /** 내 업로드의 상태. 보관 기간이 지난 행은 없는 것이다. */
    Optional<UploadStatus> findStatus(Long userId, Long uploadId, Instant now);

    /** 내 업로드 목록. created_at, id 내림차순이며 result 컬럼은 읽지 않는다. */
    List<UploadResponse> findSummaries(Long userId, Instant now);

    /** 내 업로드 1건의 상태. result 컬럼은 읽지 않는다. */
    Optional<UploadResponse> findSummary(Long userId, Long uploadId, Instant now);

    /** 후보까지 읽는 내 업로드 1건. */
    Optional<Upload> findVisible(Long userId, Long uploadId, Instant now);

    /** 순서 대기나 처리 중인 내 업로드가 있는지. */
    boolean existsActive(Long userId);

    /** 보관 기간이 남은 내 READY 업로드 수. */
    long countReady(Long userId, Instant now);

    /** 그 업로드가 순서 대기나 처리 중인지. 뒤 처리용이라 회원 조건이 없다. */
    boolean isActive(Long uploadId);

    /** 돌려줄 예약을 정하는 데 필요한, 접수 뒤 바뀌지 않는 값. 뒤 처리용이라 회원 조건이 없다. */
    Optional<UploadReservation> findReservation(Long uploadId);

    /** {@link #findReservation(Long)}의 내 업로드 조회. */
    Optional<UploadReservation> findReservation(Long userId, Long uploadId);

    /** 순서 대기나 처리 중인 모든 업로드의 id. 재시작 정리만 쓴다. */
    List<Long> findActiveIds();

    /** QUEUED를 PROCESSING으로 바꾼다. */
    long start(Long uploadId, Instant now);

    /** 상태가 {@code from} 중 하나면 READY로 바꾸고 예약 날짜를 비운다. */
    long complete(Long uploadId, Collection<UploadStatus> from, UploadReadyValues values);

    /** 진행 중이면 FAILED로 바꾸고 예약 날짜를 비운다. */
    long fail(Long uploadId, UploadFailureCode failureCode, Instant finishedAt, Instant expiresAt);

    /** 진행 중인 내 업로드를 지운다. */
    long deleteActive(Long userId, Long uploadId);

    /** QUEUED 행을 지운다. */
    long deleteQueued(Long uploadId);

    /** 보관 기간이 남은 내 READY나 FAILED 업로드를 지운다. */
    long deleteFinished(Long userId, Long uploadId, Instant now);

    /** 보관 기간이 지난 행을 지운다. 회원 조건이 없으며 정리 작업만 쓴다. */
    long deleteExpired(Instant now);
}
