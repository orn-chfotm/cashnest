package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.upload.duplicate.DuplicateAnswer;
import com.cashnest.upload.extract.TextAnswer;
import com.cashnest.upload.service.UploadRecovery;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

/** 접수한 뒤의 순서 대기, 취소, 자리 부족, 한도, 사용량(API 계약 §8 사용량 표)을 API로 확인한다. 대기 자리는 2다. */
class UploadProcessingApiTest extends UploadFlowTestSupport {

    @Autowired
    private UploadRecovery recovery;

    // ---- 순서 대기 ----

    @Test
    void acceptDoesNotWaitForAiAndProcessesInOrder() throws Exception {
        ai.hold();
        List<Long> ids = new ArrayList<>();
        for (String marker : List.of("첫째가게", "둘째가게", "셋째가게")) {
            Member member = newMember();
            JsonNode accepted = accepted(member, "template.csv", pairedCsv(member, marker));
            ids.add(accepted.path("id").asLong());
            // 첫 작업이 AI에 들어간 뒤에 다음 파일을 올린다
            awaitAiCalls(1);
            if (ids.size() > 1) {
                assertThat(string(accepted, "status")).isEqualTo("QUEUED");
            }
        }
        assertThat(statusOf(ids.get(0))).isEqualTo("PROCESSING");
        assertThat(statusOf(ids.get(1))).isEqualTo("QUEUED");
        assertThat(statusOf(ids.get(2))).isEqualTo("QUEUED");

        ai.releaseOne();
        awaitStatus(ids.get(0), "READY");
        awaitAiCalls(2);
        assertThat(statusOf(ids.get(1))).isEqualTo("PROCESSING");
        assertThat(statusOf(ids.get(2))).isEqualTo("QUEUED");
        ai.releaseOne();
        awaitStatus(ids.get(1), "READY");
        awaitAiCalls(3);
        assertThat(statusOf(ids.get(2))).isEqualTo("PROCESSING");
        ai.releaseOne();
        awaitStatus(ids.get(2), "READY");

        assertThat(ai.requests.get(1).userText()).contains("둘째가게");
        assertThat(ai.requests.get(2).userText()).contains("셋째가게");
    }

    // ---- 취소 ----

    @Test
    void cancellingAQueuedUploadNeverCallsAiAndReturnsTheUsage() throws Exception {
        ai.hold();
        Member first = newMember();
        accepted(first, "template.csv", pairedCsv(first, "첫째가게"));
        awaitAiCalls(1);
        Member second = newMember();
        long queued = accepted(second, "template.csv", pairedCsv(second, "둘째가게")).path("id").asLong();
        assertThat(used(second.id())).isEqualTo(1);

        cancelUpload(second, queued);
        ai.releaseAll();
        drainQueue();

        assertThat(row(queued)).isNull();
        assertThat(used(second.id())).isZero();
        assertThat(ai.requests).hasSize(1);
    }

    @Test
    void cancellingWhileCheckingStopsTheSecondCallAndDoesNotBringTheUploadBack() throws Exception {
        ai.hold();
        Member member = newMember();
        long id = accepted(member, "template.csv", manyPairsCsv(member, 40)).path("id").asLong();
        awaitAiCalls(1);

        cancelUpload(member, id);
        ai.releaseAll();
        drainQueue();

        assertThat(row(id)).isNull();
        assertThat(uploadCount(member.id())).isZero();
        assertThat(used(member.id())).isZero();
        assertThat(ai.requests).hasSize(1);
    }

    /** 추출(PA5) 구현이 필요하다. */
    @Test
    void cancellingWhileExtractingSkipsTheDuplicateCheck() throws Exception {
        ai.hold();
        Member member = newMember();
        insertLedger(member, 12000, "가상식당");
        long id = accepted(member, "memo.txt", utf8("12월 1일 행복식당 12000원\n")).path("id").asLong();
        awaitAiCalls(1);

        cancelUpload(member, id);
        ai.releaseAll();
        drainQueue();

        assertThat(row(id)).isNull();
        assertThat(used(member.id())).isZero();
        assertThat(ai.requests).extracting(request -> (Object) request.resultType())
                .containsExactly(TextAnswer.class);
    }

    // ---- 자리 부족과 한도 ----

    @Test
    void fullQueueRejectsAiUploadWithoutRowOrUsage() throws Exception {
        fillQueue();
        Member member = newMember();

        rejected(upload(member, "memo.txt", utf8("가상 구매 1000원\n")), 503, "UPLOAD_QUEUE_FULL");

        assertThat(uploadCount(member.id())).isZero();
        assertThat(used(member.id())).isZero();
    }

    @Test
    void fullQueueLetsPairedTemplateBecomeReadyUnchecked() throws Exception {
        fillQueue();
        Member member = newMember();

        JsonNode accepted = accepted(member, "template.csv", pairedCsv(member, "가상식당"));

        assertUncheckedTemplate(member, accepted);
        assertThat(used(member.id())).isZero();
    }

    @Test
    void usageLimitRejectsAiUploadWithoutRow() throws Exception {
        Member member = newMember();
        setUsage(member.id(), TODAY, 20);

        rejected(upload(member, "memo.txt", utf8("가상 구매 1000원\n")), 429, "AI_USAGE_LIMIT_EXCEEDED");

        assertThat(uploadCount(member.id())).isZero();
        assertThat(used(member.id())).isEqualTo(20);
    }

    @Test
    void usageLimitLetsPairedTemplateBecomeReadyUnchecked() throws Exception {
        Member member = newMember();
        setUsage(member.id(), TODAY, 20);

        JsonNode accepted = accepted(member, "template.csv", pairedCsv(member, "가상식당"));

        assertUncheckedTemplate(member, accepted);
        assertThat(used(member.id())).isEqualTo(20);
    }

    // ---- 사용량 표 ----

    /** 접수할 때 1회를 예약하고, READY면 확정되며 버려도 1회다. */
    @Test
    void usageIsReservedOnAcceptAndKeptAfterReadyAndDiscard() throws Exception {
        ai.hold();
        Member member = newMember();
        long id = accepted(member, "template.csv", pairedCsv(member, "가상식당")).path("id").asLong();
        assertThat(used(member.id())).isEqualTo(1);

        ai.releaseAll();
        awaitStatus(id, "READY");
        assertThat(used(member.id())).isEqualTo(1);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .delete("/api/uploads/" + id)
                        .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", CSRF_TOKEN), member.access())
                        .header("X-XSRF-TOKEN", CSRF_TOKEN))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isNoContent());

        assertThat(used(member.id())).isEqualTo(1);
    }

    /** 서버 중단: 재시작 정리가 1회를 돌려준다. */
    @Test
    void usageIsReturnedWhenTheServerStops() throws Exception {
        ai.hold();
        Member member = newMember();
        long id = accepted(member, "template.csv", pairedCsv(member, "가상식당")).path("id").asLong();
        awaitAiCalls(1);

        recovery.recover();
        ai.releaseAll();
        drainQueue();

        assertThat(statusOf(id)).isEqualTo("FAILED");
        assertThat(row(id).get("failure_code")).isEqualTo("SERVER_STOPPED");
        assertThat(used(member.id())).isZero();
    }

    /** 템플릿: 비교할 쌍이 없으면 예약하지 않는다. */
    @Test
    void templateWithoutPairsReservesNothing() throws Exception {
        Member member = newMember();

        accepted(member, "template.csv", templateCsvOf(expenseRow(1000, "식비", "점심")));

        assertThat(usageRows(member.id())).isEmpty();
    }

    /** 템플릿: 중복 확인이 실패하면 돌려준다. */
    @Test
    void usageIsReturnedWhenTemplateDuplicateCheckFails() throws Exception {
        Member member = newMember();
        ai.fail(DuplicateAnswer.class);

        long id = accepted(member, "template.csv", pairedCsv(member, "가상식당")).path("id").asLong();
        awaitStatus(id, "READY");

        assertThat(row(id).get("duplicate_check")).isEqualTo("FAILED");
        assertThat(ai.requests).hasSize(1);
        assertThat(used(member.id())).isZero();
    }

    // FAILED와 완성 전 취소, 다른 입력의 중복 확인 실패, 0건은 UploadFlowApiTest와 위의 취소 테스트가 확인한다

    // ---- 도움 ----

    /** 처리 중 1개와 대기 2개를 만든다. */
    private void fillQueue() throws Exception {
        for (int i = 0; i < 3; i++) {
            FakeWork work = gated();
            accept(newUserId(), aiDraft(work));
            if (i == 0) {
                work.awaitStarted();
            }
        }
    }

    private void assertUncheckedTemplate(Member member, JsonNode accepted) throws Exception {
        assertThat(string(accepted, "status")).isEqualTo("READY");
        assertThat(string(accepted, "duplicateCheck")).isEqualTo("FAILED");
        JsonNode candidates = getData(member, "/api/uploads/" + accepted.path("id").asLong()).path("candidates");
        assertThat(string(candidates.get(0).path("duplicate"), "status")).isEqualTo("UNCHECKED");
        assertThat(ai.requests).isEmpty();
    }
}
