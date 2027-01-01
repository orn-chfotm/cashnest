package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.upload.duplicate.DuplicateAnswer;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 서버가 직접 표시한 중복 의심의 상태와 사용량을 API로 확인한다. 업로드 처리 필수 테스트 18. 대기 자리는 2다. */
class UploadSameLedgerMarkApiTest extends UploadFlowTestSupport {

    private static final String REASON = "날짜, 금액, 메모가 같은 거래가 있습니다.";

    @Test
    void templateWithOnlySameRowsIsReadyInTheAcceptResponseWithoutUsage() throws Exception {
        Member member = newMember();
        insertLedger(member, 12000, "가상식당");

        JsonNode accepted = accepted(member, "template.csv", templateCsvOf(expenseRow(12000, "식비", "가상식당")));

        assertThat(string(accepted, "status")).isEqualTo("READY");
        assertThat(string(accepted, "duplicateCheck")).isEqualTo("NOT_NEEDED");
        assertThat(accepted.path("duplicateCount").asInt()).isEqualTo(1);
        JsonNode candidates = candidatesOf(member, accepted);
        assertMarked(candidates.get(0));
        assertThat(ai.requests).isEmpty();
        assertThat(usageRows(member.id())).isEmpty();
    }

    @Test
    void sameRowsAndAskedRowsEndAsDoneWhenEveryCallSucceeds() throws Exception {
        Member member = newMember();

        JsonNode accepted = accepted(member, "template.csv", mixedCsv(member, 1));
        JsonNode detail = readyDetail(member, accepted.path("id").asLong());

        assertThat(string(detail.path("upload"), "duplicateCheck")).isEqualTo("DONE");
        assertThat(detail.path("upload").path("duplicateCount").asInt()).isEqualTo(2);
        JsonNode candidates = detail.path("candidates");
        assertMarked(candidates.get(0));
        assertThat(string(candidates.get(1).path("duplicate"), "reason")).isEqualTo("같은 날 같은 금액입니다.");
        assertThat(candidates.get(2).path("duplicate").isNull()).isTrue();
        assertThat(ai.requests).singleElement()
                .satisfies(request -> assertThat(request.userText()).doesNotContain("같은가게"));
        assertThat(used(member.id())).isEqualTo(1);
    }

    @Test
    void secondCallFailureKeepsTheMarkedRow() throws Exception {
        Member member = newMember();
        ai.failCall(2);

        JsonNode accepted = accepted(member, "template.csv", mixedCsv(member, 11));
        JsonNode detail = readyDetail(member, accepted.path("id").asLong());

        assertThat(ai.requests).extracting(request -> (Object) request.resultType())
                .containsExactly(DuplicateAnswer.class, DuplicateAnswer.class);
        assertThat(string(detail.path("upload"), "duplicateCheck")).isEqualTo("FAILED");
        assertFailedCheck(detail.path("upload"), detail.path("candidates"), 11);
        assertThat(used(member.id())).isZero();
    }

    @Test
    void templateWithoutUsageLeftKeepsTheMarkedRow() throws Exception {
        Member member = newMember();
        setUsage(member.id(), TODAY, 20);

        JsonNode accepted = accepted(member, "template.csv", mixedCsv(member, 1));

        assertThat(string(accepted, "status")).isEqualTo("READY");
        assertThat(string(accepted, "duplicateCheck")).isEqualTo("FAILED");
        assertFailedCheck(accepted, candidatesOf(member, accepted), 1);
        assertThat(ai.requests).isEmpty();
        assertThat(used(member.id())).isEqualTo(20);
    }

    @Test
    void templateWithoutQueueSpaceKeepsTheMarkedRow() throws Exception {
        for (int i = 0; i < 3; i++) {
            FakeWork work = gated();
            accept(newUserId(), aiDraft(work));
            if (i == 0) {
                work.awaitStarted();
            }
        }
        Member member = newMember();

        JsonNode accepted = accepted(member, "template.csv", mixedCsv(member, 1));

        assertThat(string(accepted, "status")).isEqualTo("READY");
        assertThat(string(accepted, "duplicateCheck")).isEqualTo("FAILED");
        assertFailedCheck(accepted, candidatesOf(member, accepted), 1);
        assertThat(ai.requests).isEmpty();
        assertThat(used(member.id())).isZero();
    }

    @Test
    void otherSpreadsheetWithOnlySameRowsSkipsTheCheckAndCountsOnce() throws Exception {
        Member member = newMember();
        insertLedger(member, 12000, "행복식당");

        JsonNode accepted = accepted(member, "card.csv", otherCsv());
        JsonNode detail = readyDetail(member, accepted.path("id").asLong());

        assertThat(string(detail.path("upload"), "duplicateCheck")).isEqualTo("NOT_NEEDED");
        assertThat(detail.path("upload").path("duplicateCount").asInt()).isEqualTo(1);
        assertMarked(detail.path("candidates").get(0));
        assertThat(ai.requests).isNotEmpty()
                .noneMatch(request -> request.resultType() == DuplicateAnswer.class);
        assertThat(used(member.id())).isEqualTo(1);
    }

    // 첫 행은 내 거래와 같고, 이어지는 asked개 행은 비슷하기만 하며, 마지막 행은 비슷한 거래가 없다
    private byte[] mixedCsv(Member member, int asked) {
        insertLedger(member, 500, "같은가게");
        List<String> rows = new ArrayList<>();
        rows.add(expenseRow(500, "식비", "같은가게"));
        for (int i = 1; i <= asked; i++) {
            insertLedger(member, 1000 + i, "가상 거래 " + i);
            rows.add(expenseRow(1000 + i, "식비", "가상 구매 " + i));
        }
        rows.add(expenseRow(90000, "식비", "혼자"));
        return templateCsvOf(rows.toArray(String[]::new));
    }

    private JsonNode candidatesOf(Member member, JsonNode accepted) throws Exception {
        return getData(member, "/api/uploads/" + accepted.path("id").asLong()).path("candidates");
    }

    private void assertFailedCheck(JsonNode upload, JsonNode candidates, int asked) {
        assertThat(upload.path("duplicateCount").asInt()).isEqualTo(1);
        assertThat(candidates.size()).isEqualTo(asked + 2);
        assertMarked(candidates.get(0));
        for (int i = 1; i <= asked; i++) {
            JsonNode duplicate = candidates.get(i).path("duplicate");
            assertThat(string(duplicate, "status")).isEqualTo("UNCHECKED");
            assertThat(duplicate.path("reason").isNull()).isTrue();
            assertOnlyLedgerMatch(duplicate);
        }
        assertThat(candidates.get(asked + 1).path("duplicate").isNull()).isTrue();
    }

    private void assertMarked(JsonNode candidate) {
        JsonNode duplicate = candidate.path("duplicate");
        assertThat(string(duplicate, "status")).isEqualTo("SUSPECTED");
        assertThat(string(duplicate, "reason")).isEqualTo(REASON);
        assertThat(duplicate.path("matchCount").asInt()).isEqualTo(1);
        assertOnlyLedgerMatch(duplicate);
    }

    // 상대가 내 기존 거래 하나뿐이다. 내 거래는 행 번호가 null이다
    private void assertOnlyLedgerMatch(JsonNode duplicate) {
        JsonNode matches = duplicate.path("matches");
        assertThat(matches.size()).isEqualTo(1);
        assertThat(string(matches.get(0), "source")).isEqualTo("LEDGER");
        assertThat(matches.get(0).path("rowNumber").isNull()).isTrue();
    }
}
