package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.ai.code.AiExceptionCode;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.code.UploadExceptionCode;
import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.UploadFailureCode;
import com.cashnest.upload.domain.UploadSourceType;
import com.cashnest.upload.domain.UploadStatus;
import com.cashnest.upload.dto.UploadResponse;
import com.cashnest.upload.service.UploadDraft;
import com.cashnest.upload.service.UploadResult;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** 접수와 뒤 처리(BE 테스트 규칙 3, 데이터 모델 §8 '접수', API 계약 §8 사용량). 대기 자리는 2다. */
@ExtendWith(OutputCaptureExtension.class)
class UploadIntakeTest extends UploadTestSupport {

    private void cancel(Member member, long uploadId) throws Exception {
        mockMvc.perform(csrfPost("/api/uploads/" + uploadId + "/cancel")
                        .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN), member.access()))
                .andExpect(status().isNoContent());
    }

    /** 처리 중 1개와 대기 2개를 만들어 실행기를 가득 채운다. */
    private List<FakeWork> fillQueue() throws Exception {
        List<FakeWork> filled = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            FakeWork work = gated();
            accept(newUserId(), aiDraft(work));
            if (i == 0) {
                work.awaitStarted();
            }
            filled.add(work);
        }
        return filled;
    }

    @Test
    @DisplayName("(규칙 3-1) 접수는 AI를 기다리지 않고 1회를 예약하며 접수한 순서대로 처리한다")
    void acceptReturnsImmediatelyAndProcessesInOrder() throws Exception {
        long firstUser = newUserId();
        long secondUser = newUserId();
        long thirdUser = newUserId();
        FakeWork first = gated();
        FakeWork second = gated();
        FakeWork third = gated();

        UploadResponse a = accept(firstUser, aiDraft(first));
        assertThat(a.status()).isIn(UploadStatus.QUEUED, UploadStatus.PROCESSING);
        assertThat(used(firstUser)).isEqualTo(1);
        first.awaitStarted();
        UploadResponse b = accept(secondUser, aiDraft(second));
        UploadResponse c = accept(thirdUser, aiDraft(third));

        assertThat(b.status()).isEqualTo(UploadStatus.QUEUED);
        assertThat(b.failureCode()).isNull();
        assertThat(b.candidateCount()).isNull();
        assertThat(b.duplicateCheck()).isNull();
        assertThat(b.finishedAt()).isNull();
        assertThat(b.expiresAt()).isNull();
        assertThat(b.createdAt()).isNotNull();
        assertThat(statusOf(a.id())).isEqualTo("PROCESSING");
        assertThat(statusOf(b.id())).isEqualTo("QUEUED");
        assertThat(first.activeAtStart).isTrue();
        assertThat(first.daemonThread).isTrue();

        first.release();
        second.awaitStarted();
        awaitStatus(a.id(), "READY");
        assertThat(statusOf(b.id())).isEqualTo("PROCESSING");
        assertThat(statusOf(c.id())).isEqualTo("QUEUED");
        assertThat(third.calls).hasValue(0);
        second.release();
        third.awaitStarted();
        third.release();
        awaitStatus(c.id(), "READY");
        assertThat(used(firstUser)).isEqualTo(1);
    }

    @Test
    @DisplayName("(규칙 3-2) 대기 중 취소하면 AI를 부르지 않고 사용량이 돌아오며 자리에 다른 회원이 바로 접수된다")
    void cancellingAQueuedUploadFreesItsSlot() throws Exception {
        List<FakeWork> filled = new ArrayList<>();
        FakeWork running = gated();
        accept(newUserId(), aiDraft(running));
        running.awaitStarted();
        Member waiting = newMember();
        FakeWork cancelled = gated();
        UploadResponse queued = accept(waiting.id(), aiDraft(cancelled));
        FakeWork behind = gated();
        accept(newUserId(), aiDraft(behind));
        long rejected = newUserId();
        assertQueueFull(() -> intake.accept(rejected, aiDraft(gated())));

        cancel(waiting, queued.id());
        assertThat(row(queued.id())).isNull();
        assertThat(used(waiting.id())).isZero();
        FakeWork replacement = gated();
        UploadResponse accepted = accept(newUserId(), aiDraft(replacement));

        running.release();
        behind.release();
        replacement.release();
        awaitStatus(accepted.id(), "READY");
        assertThat(cancelled.calls).hasValue(0);
    }

    @Test
    @DisplayName("작업이 시작할 때 행이 진행 중이 아니면 AI를 부르지 않는다")
    void jobsOfRemovedRowsDoNotRun() throws Exception {
        FakeWork running = gated();
        accept(newUserId(), aiDraft(running));
        running.awaitStarted();
        FakeWork gone = gated();
        UploadResponse queued = accept(newUserId(), aiDraft(gone));
        jdbc.update("DELETE FROM uploads WHERE id = ?", queued.id());

        running.release();
        drainQueue();

        assertThat(gone.calls).hasValue(0);
    }

    @Test
    @DisplayName("(규칙 3-3) 처리 중 취소 뒤 늦은 결과는 업로드를 되살리지 않고 새 업로드는 앞 작업 뒤에 시작한다")
    void lateResultsDoNotReviveACancelledUpload() throws Exception {
        Member member = newMember();
        FakeWork old = gated();
        UploadResponse first = accept(member.id(), aiDraft(old));
        old.awaitStarted();

        cancel(member, first.id());
        assertThat(used(member.id())).isZero();
        FakeWork next = gated();
        UploadResponse second = accept(member.id(), aiDraft(next));
        assertThat(second.status()).isEqualTo(UploadStatus.QUEUED);
        assertThat(statusOf(second.id())).isEqualTo("QUEUED");
        assertThat(next.calls).hasValue(0);

        old.release();
        next.awaitStarted();
        assertThat(old.activeAfterRelease).isFalse();
        assertThat(row(first.id())).isNull();
        assertThat(uploadCount(member.id())).isEqualTo(1);
        assertThat(used(member.id())).isEqualTo(1);
        next.release();
        awaitStatus(second.id(), "READY");
    }

    @Test
    @DisplayName("(규칙 3-4) 자리가 차면 503이고 행과 사용량이 남지 않는다")
    void fullQueueRejectsWithoutSideEffects() throws Exception {
        fillQueue();
        long userId = newUserId();

        assertQueueFull(() -> intake.accept(userId, aiDraft(gated())));

        assertThat(uploadCount(userId)).isZero();
        assertThat(used(userId)).isZero();
    }

    @Test
    @DisplayName("(규칙 3-4) 자리가 차면 비교할 쌍이 있는 템플릿은 READY, duplicateCheck FAILED, 0회다")
    void fullQueueCompletesATemplate() throws Exception {
        fillQueue();
        long userId = newUserId();
        FakeWork work = gated();

        UploadResponse response = accept(userId, pairedTemplate(work));

        assertReadyWithoutDuplicateCheck(response, userId);
        assertThat(work.calls).hasValue(0);
    }

    @Test
    @DisplayName("한도를 다 쓰면 템플릿은 READY, duplicateCheck FAILED이고 다른 입력은 429다")
    void exhaustedLimitCompletesATemplateOnly() throws Exception {
        long userId = newUserId();
        setUsage(userId, TODAY, 20);

        assertRejected(() -> intake.accept(userId, aiDraft(gated())), AiExceptionCode.AI_USAGE_LIMIT_EXCEEDED);
        assertThat(uploadCount(userId)).isZero();
        UploadResponse response = accept(userId, pairedTemplate(gated()));

        assertThat(response.status()).isEqualTo(UploadStatus.READY);
        assertThat(response.duplicateCheck()).isEqualTo(DuplicateCheck.FAILED);
        assertThat(used(userId)).isEqualTo(20);
    }

    private void assertReadyWithoutDuplicateCheck(UploadResponse response, long userId) {
        assertThat(response.status()).isEqualTo(UploadStatus.READY);
        assertThat(response.duplicateCheck()).isEqualTo(DuplicateCheck.FAILED);
        assertThat(response.candidateCount()).isEqualTo(1);
        assertThat(statusOf(response.id())).isEqualTo("READY");
        assertThat(used(userId)).isZero();
    }

    @Test
    @DisplayName("(사용량 표) 비교할 쌍이 없는 템플릿은 예약 없이 바로 READY다")
    void plainTemplateIsReadyWithoutReservation() throws Exception {
        long userId = newUserId();

        UploadResponse response = accept(userId, plainTemplate());

        assertThat(response.status()).isEqualTo(UploadStatus.READY);
        assertThat(response.sourceType()).isEqualTo(UploadSourceType.TEMPLATE);
        assertThat(response.duplicateCheck()).isEqualTo(DuplicateCheck.NOT_NEEDED);
        assertThat(response.candidateCount()).isEqualTo(1);
        assertThat(response.errorCount()).isZero();
        assertThat(response.duplicateCount()).isZero();
        assertThat(response.finishedAt()).isEqualTo(clock.instant());
        assertThat(response.expiresAt()).isEqualTo(clock.instant().plusSeconds(7 * 24 * 3600));
        assertThat(usageRows(userId)).isEmpty();
    }

    @Test
    @DisplayName("(사용량 표) READY는 0건이어도 1회다")
    void readyCountsOnceEvenWithoutCandidates() throws Exception {
        long userId = newUserId();

        UploadResponse response = accept(userId, aiDraft(immediate(() -> completed(DuplicateCheck.NOT_NEEDED))));

        awaitStatus(response.id(), "READY");
        assertThat(row(response.id()).get("candidate_count")).isEqualTo(0);
        assertThat(used(userId)).isEqualTo(1);
    }

    private static Stream<Arguments> failures() {
        return Stream.of(
                failure("AI 실패", () -> {
                    throw new ApplicationException(AiExceptionCode.AI_UNAVAILABLE);
                }, UploadFailureCode.AI_UNAVAILABLE),
                failure("다른 ApplicationException", () -> {
                    throw new ApplicationException(UploadExceptionCode.UPLOAD_NO_ROWS);
                }, UploadFailureCode.PROCESSING_ERROR),
                failure("RuntimeException", () -> {
                    throw new IllegalStateException("boom");
                }, UploadFailureCode.PROCESSING_ERROR),
                failure("Error", () -> {
                    throw new AssertionError("boom");
                }, UploadFailureCode.PROCESSING_ERROR),
                failure("열을 알아보지 못함",
                        () -> new UploadResult.Failed(UploadFailureCode.COLUMNS_NOT_RECOGNIZED),
                        UploadFailureCode.COLUMNS_NOT_RECOGNIZED));
    }

    private static Arguments failure(String name, Supplier<UploadResult> result, UploadFailureCode code) {
        return Arguments.of(name, result, code);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("failures")
    @DisplayName("(사용량 표) 작업이 실패하면 FAILED이고 1회를 돌려주며 실행기는 다음 작업을 처리한다")
    void failedWorkRefunds(String name, Supplier<UploadResult> result, UploadFailureCode code) throws Exception {
        long userId = newUserId();

        UploadResponse response = accept(userId, aiDraft(immediate(result)));

        awaitStatus(response.id(), "FAILED");
        assertThat(row(response.id()).get("failure_code")).isEqualTo(code.name());
        assertThat(used(userId)).isZero();
        UploadResponse next = accept(userId, aiDraft(immediate(() -> completed(DuplicateCheck.DONE))));
        awaitStatus(next.id(), "READY");
    }

    @Test
    @DisplayName("(사용량 표) 템플릿의 중복 확인이 성공하면 1회, 실패하면 0회, 다른 입력의 실패는 1회다")
    void duplicateCheckOutcomesAndUsage() throws Exception {
        long done = newUserId();
        UploadResponse a = accept(done, pairedTemplate(immediate(() -> completed(DuplicateCheck.DONE))));
        assertThat(a.status()).isIn(UploadStatus.QUEUED, UploadStatus.PROCESSING, UploadStatus.READY);
        awaitStatus(a.id(), "READY");
        assertThat(used(done)).isEqualTo(1);

        long failed = newUserId();
        UploadResponse b = accept(failed, pairedTemplate(immediate(() -> completed(DuplicateCheck.FAILED))));
        awaitStatus(b.id(), "READY");
        assertThat(used(failed)).isZero();

        long other = newUserId();
        UploadResponse c = accept(other, aiDraft(immediate(() -> completed(DuplicateCheck.FAILED))));
        awaitStatus(c.id(), "READY");
        assertThat(used(other)).isEqualTo(1);
    }

    @Test
    @DisplayName("실패로 바꾸는 것까지 실패하면 행은 진행 중으로 남고 실행기는 계속 돈다")
    void aFailingFailureTransitionLeavesTheRowActive(CapturedOutput output) throws Exception {
        long userId = newUserId();
        rejectUsageDecrement(userId);

        UploadResponse response = accept(userId, aiDraft(immediate(() -> {
            throw new IllegalStateException("boom");
        })));
        drainQueue();

        assertThat(statusOf(response.id())).isEqualTo("PROCESSING");
        assertThat(used(userId)).isEqualTo(1);
        assertThat(output.getAll().lines().filter(line -> line.contains(" ERROR ") && line.contains("upload")))
                .isNotEmpty();
    }

    private static Stream<Arguments> unexpectedFailures() {
        String secret = "SECRET-4f2a";
        return Stream.of(
                Arguments.of("IllegalStateException", (Supplier<UploadResult>) () -> {
                    throw new IllegalStateException(secret, new IllegalArgumentException(secret + "-cause"));
                }),
                Arguments.of("AssertionError", (Supplier<UploadResult>) () -> {
                    throw new AssertionError(secret);
                }),
                Arguments.of("ApplicationException", (Supplier<UploadResult>) () -> {
                    throw new ApplicationException(UploadExceptionCode.UPLOAD_NO_ROWS);
                }));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unexpectedFailures")
    @DisplayName("예상하지 못한 처리 오류는 업로드 id와 예외 클래스 이름만 ERROR 한 줄로 남긴다")
    void unexpectedFailureIsLoggedInOneLine(String exceptionName, Supplier<UploadResult> result,
            CapturedOutput output) throws Exception {
        UploadResponse response = accept(newUserId(), aiDraft(immediate(result)));
        awaitStatus(response.id(), "FAILED");
        drainQueue();

        assertThat(output.getAll().lines().filter(line -> line.contains(" ERROR ")))
                .singleElement()
                .satisfies(line -> assertThat(line)
                        .containsPattern("uploadId=" + response.id() + "\\b")
                        .contains(exceptionName));
        assertThat(output.getAll())
                .doesNotContain("SECRET-4f2a", "card.xlsx", "\tat ", "Caused by",
                        UploadExceptionCode.UPLOAD_NO_ROWS.getMessage());
    }

    @Test
    @DisplayName("AI 실패는 처리 오류의 로그를 남기지 않는다")
    void aiFailureLeavesNoErrorLog(CapturedOutput output) throws Exception {
        UploadResponse response = accept(newUserId(), aiDraft(immediate(() -> {
            throw new ApplicationException(AiExceptionCode.AI_UNAVAILABLE);
        })));
        awaitStatus(response.id(), "FAILED");
        drainQueue();

        assertThat(output.getAll().lines().filter(line -> line.contains(" ERROR "))).isEmpty();
    }

    @Test
    @DisplayName("접수 거절 순서: 처리 중 409, 확인 대기 10건 409, 한도 429, 자리 503")
    void rejectionOrder() throws Exception {
        fillQueue();
        long userId = newUserId();
        setUsage(userId, TODAY, 20);
        for (int i = 0; i < 10; i++) {
            insertReady(userId);
        }
        long active = insertActive(userId, "PROCESSING", "TEXT", null);

        assertRejected(() -> intake.accept(userId, aiDraft(gated())), UploadExceptionCode.UPLOAD_IN_PROGRESS);
        assertRejected(() -> intake.accept(userId, pairedTemplate(gated())), UploadExceptionCode.UPLOAD_IN_PROGRESS);
        jdbc.update("DELETE FROM uploads WHERE id = ?", active);
        assertRejected(() -> intake.accept(userId, aiDraft(gated())),
                UploadExceptionCode.UPLOAD_REVIEW_LIMIT_EXCEEDED);
        assertRejected(() -> intake.accept(userId, plainTemplate()),
                UploadExceptionCode.UPLOAD_REVIEW_LIMIT_EXCEEDED);
        jdbc.update("DELETE FROM uploads WHERE user_id = ?", userId);
        assertRejected(() -> intake.accept(userId, aiDraft(gated())), AiExceptionCode.AI_USAGE_LIMIT_EXCEEDED);
        jdbc.update("DELETE FROM ai_usages WHERE user_id = ?", userId);
        assertQueueFull(() -> intake.accept(userId, aiDraft(gated())));
        assertThat(uploadCount(userId)).isZero();
        assertThat(used(userId)).isZero();
    }

    @Test
    @DisplayName("보관 기간이 지난 READY는 10건에 세지 않는다")
    void expiredReadyRowsDoNotCountTowardsTheLimit() throws Exception {
        long userId = newUserId();
        for (int i = 0; i < 9; i++) {
            insertReady(userId);
        }
        insertReady(userId, clock.instant(), "[]");

        assertThat(accept(userId, plainTemplate()).status()).isEqualTo(UploadStatus.READY);
    }

    @RepeatedTest(5)
    @DisplayName("(3) 같은 회원이 동시에 접수하면 1건만 생기고 사용량도 1회만 는다")
    void concurrentAcceptsOfOneUserCreateOne() throws Exception {
        long userId = newUserId();
        List<Callable<Object>> actions = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            FakeWork work = gated();
            actions.add(() -> intake.accept(userId, aiDraft(work)));
        }

        List<Object> results = atOnce(actions);

        assertThat(results.stream().filter(result -> result instanceof UploadResponse)).hasSize(1);
        assertThat(results.stream().filter(result -> !(result instanceof UploadResponse)))
                .allSatisfy(result -> assertThat(result).isInstanceOfSatisfying(ApplicationException.class,
                        e -> assertThat(e.getExceptionCode()).isEqualTo(UploadExceptionCode.UPLOAD_IN_PROGRESS)));
        assertThat(uploadCount(userId)).isEqualTo(1);
        assertThat(used(userId)).isEqualTo(1);
    }

    @RepeatedTest(5)
    @DisplayName("(7) READY 9건에서 템플릿을 동시에 접수해도 10건을 넘지 않는다")
    void concurrentTemplatesNeverExceedTheReviewLimit() throws Exception {
        long userId = newUserId();
        for (int i = 0; i < 9; i++) {
            insertReady(userId);
        }
        List<Callable<Object>> actions = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            actions.add(() -> intake.accept(userId, plainTemplate()));
        }

        List<Object> results = atOnce(actions);

        assertThat(results.stream().filter(result -> result instanceof UploadResponse)).hasSize(1);
        assertThat(results.stream().filter(result -> !(result instanceof UploadResponse)))
                .allSatisfy(result -> assertThat(result).isInstanceOfSatisfying(ApplicationException.class,
                        e -> assertThat(e.getExceptionCode()).isIn(UploadExceptionCode.UPLOAD_IN_PROGRESS,
                                UploadExceptionCode.UPLOAD_REVIEW_LIMIT_EXCEEDED)));
        assertThat(uploadCount(userId)).isEqualTo(10);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM uploads WHERE user_id = ? AND status = 'READY'",
                Integer.class, userId)).isEqualTo(10);
    }

    @Test
    @DisplayName("행을 넣지 못하면 예약한 1회를 돌려준다")
    void reservationIsCancelledWhenTheInsertFails() throws Exception {
        long userId = newUserId();
        rejectUploadInsert(userId);

        assertThatThrownBy(() -> intake.accept(userId, aiDraft(gated()))).isInstanceOf(RuntimeException.class);

        assertThat(uploadCount(userId)).isZero();
        assertThat(usageRows(userId)).containsExactly(TODAY + "|0");
    }

    @Test
    @DisplayName("파일 이름은 경로와 제어 문자를 빼고 앞 255자만 남긴다")
    void fileNameIsSanitized() throws Exception {
        UploadResult.Completed ready = completed(DuplicateCheck.NOT_NEEDED);

        UploadResponse path = accept(newUserId(),
                new UploadDraft("C:\\tmp\\sub/ca\u0000r\nd.xlsx", UploadSourceType.TEMPLATE, ready, null));
        UploadResponse longName = accept(newUserId(),
                new UploadDraft("가".repeat(300), UploadSourceType.TEMPLATE, ready, null));

        assertThat(path.fileName()).isEqualTo("card.xlsx");
        assertThat(longName.fileName()).isEqualTo("가".repeat(255));
    }

    @Test
    @DisplayName("로그에 파일 이름·후보·예외 메시지가 없다")
    void logsDoNotContainContent(CapturedOutput output) throws Exception {
        String fileSecret = "FILE-SECRET-8a1d";
        String memoSecret = "MEMO-SECRET-2b7e";
        String errorSecret = "ERROR-SECRET-9c3f";
        UploadResult.Completed withMemo = completed(DuplicateCheck.DONE, new com.cashnest.upload.domain.UploadCandidate(
                1, null, null, null, null, false, memoSecret, null, List.of(), null));

        UploadResponse ok = accept(newUserId(), new UploadDraft(fileSecret + ".xlsx", UploadSourceType.SPREADSHEET,
                null, immediate(() -> withMemo)));
        awaitStatus(ok.id(), "READY");
        UploadResponse bad = accept(newUserId(), new UploadDraft(fileSecret + ".txt", UploadSourceType.TEXT, null,
                immediate(() -> {
                    throw new IllegalStateException(errorSecret, new RuntimeException(errorSecret));
                })));
        awaitStatus(bad.id(), "FAILED");
        drainQueue();

        assertThat(output.getAll()).doesNotContain(fileSecret, memoSecret, errorSecret);
    }
}
