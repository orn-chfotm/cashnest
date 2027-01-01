package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.concat;
import static com.cashnest.upload.file.UploadFileFixtures.encode;
import static com.cashnest.upload.file.UploadFileFixtures.quadrants;
import static com.cashnest.upload.file.UploadFileFixtures.templateRows;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfRows;
import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.upload.duplicate.DuplicateAnswer;
import com.cashnest.upload.extract.ReceiptAnswer;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import tools.jackson.databind.JsonNode;

/** 접수한 파일이 처리, 후보 조회, 저장까지 이어지는지 API로 확인한다. */
@ExtendWith(OutputCaptureExtension.class)
class UploadFlowApiTest extends UploadFlowTestSupport {

    // ---- 종류별 전체 흐름 ----

    @ParameterizedTest
    @ValueSource(strings = {"template.xlsx", "template.csv"})
    void templateIsReadyInTheAcceptResponseWithoutAi(String fileName) throws Exception {
        Member member = newMember();
        byte[] content = fileName.endsWith("xlsx")
                ? xlsxOfRows(templateRows(1))
                : templateCsvOf("2026-12-01,지출,1000,식비,점심,카드");

        JsonNode accepted = accepted(member, fileName, content);

        assertThat(string(accepted, "sourceType")).isEqualTo("TEMPLATE");
        assertThat(string(accepted, "status")).isEqualTo("READY");
        assertThat(string(accepted, "duplicateCheck")).isEqualTo("NOT_NEEDED");
        assertThat(ai.requests).isEmpty();
        assertThat(usageRows(member.id())).isEmpty();
        JsonNode candidate = assertCandidatesThenSave(member, accepted, 1);
        assertThat(candidate.path("categoryId").asLong()).isEqualTo(categoryId(member, "EXPENSE", "식비"));
        assertThat(candidate.path("categoryRecommended").asBoolean()).isFalse();
    }

    @Test
    void templateWithSimilarLedgerIsCheckedByAiAndSaved() throws Exception {
        Member member = newMember();

        JsonNode accepted = accepted(member, "template.csv", pairedCsv(member, "가상식당"));
        long id = accepted.path("id").asLong();
        JsonNode detail = readyDetail(member, id);

        assertThat(string(detail.path("upload"), "duplicateCheck")).isEqualTo("DONE");
        assertThat(string(detail.path("candidates").get(0).path("duplicate"), "status")).isEqualTo("SUSPECTED");
        assertThat(ai.requests).extracting(request -> (Object) request.resultType())
                .containsExactly(DuplicateAnswer.class);
        assertThat(used(member.id())).isEqualTo(1);
        saveAll(member, id, detail.path("candidates"));
        assertThat(ledgerCount(member)).isEqualTo(2);
        assertThat(row(id)).isNull();
    }

    @Test
    void fortyPairsAreAskedInFourCallsAndCountOnce() throws Exception {
        Member member = newMember();

        JsonNode accepted = accepted(member, "template.csv", manyPairsCsv(member, 40));
        JsonNode detail = readyDetail(member, accepted.path("id").asLong());

        assertThat(string(detail.path("upload"), "duplicateCheck")).isEqualTo("DONE");
        assertThat(ai.requests).extracting(request -> (Object) request.resultType())
                .containsExactly(DuplicateAnswer.class, DuplicateAnswer.class, DuplicateAnswer.class,
                        DuplicateAnswer.class);
        assertThat(used(member.id())).isEqualTo(1);
    }

    /** 추출(PA5) 구현이 필요하다. */
    @Test
    void otherSpreadsheetIsExtractedAndSaved() throws Exception {
        assertExtractedFlow("card.csv", otherCsv(), "SPREADSHEET");
    }

    /** 추출(PA5) 구현이 필요하다. */
    @Test
    void receiptPhotoIsExtractedAndSaved() throws Exception {
        assertExtractedFlow("receipt.jpg", encode(quadrants(320, 160), "jpg"), "RECEIPT");
    }

    /** 추출(PA5) 구현이 필요하다. */
    @Test
    void textIsExtractedAndSaved() throws Exception {
        assertExtractedFlow("memo.txt", utf8("12월 1일 행복식당 12000원\n"), "TEXT");
    }

    @Test
    void duplicatesAreMarkedForRowsWithoutType() throws Exception {
        Member member = newMember();
        insertLedger(member, 12000, "가상식당");
        ai.typeRule = "UNKNOWN";

        JsonNode accepted = accepted(member, "card.csv",
                utf8("이용일,이용금액,가맹점\n2026-12-01,12000,행복식당\n2026-12-01,12000,행복식당 2호점\n"));
        JsonNode detail = readyDetail(member, accepted.path("id").asLong());

        assertThat(string(detail.path("upload"), "duplicateCheck")).isEqualTo("DONE");
        JsonNode candidates = detail.path("candidates");
        assertThat(candidates.size()).isEqualTo(2);
        for (JsonNode candidate : candidates) {
            assertThat(candidate.path("type").isNull()).isTrue();
            assertThat(string(candidate.path("duplicate"), "status")).isEqualTo("SUSPECTED");
        }
        assertThat(candidates.get(0).path("duplicate").path("matches").get(0).path("type").asString())
                .isEqualTo("EXPENSE");
        // 저장해 둔 JSON을 다시 읽은 응답이다. FILE 상대의 유형은 null로 실린다
        JsonNode fileMatch = candidates.get(1).path("duplicate").path("matches").get(1);
        assertThat(fileMatch.path("source").asString()).isEqualTo("FILE");
        // 상대는 머리글이 1행인 파일의 첫 데이터 행이다
        assertThat(fileMatch.path("rowNumber").asInt()).isEqualTo(2);
        assertThat(fileMatch.has("type")).isTrue();
        assertThat(fileMatch.path("type").isNull()).isTrue();
    }

    // ---- 실패와 0건 ----

    /** 추출(PA5) 구현이 필요하다. */
    @Test
    void unrecognizedColumnsFailWithoutCountingUsage() throws Exception {
        Member member = newMember();

        // 대역은 A열을 날짜로 답하지만 이 파일의 A열은 날짜가 아니다
        JsonNode accepted = accepted(member, "card.csv", utf8("가게,이름,비고\n가,나,다\n라,마,바\n"));

        assertFailed(member, accepted.path("id").asLong(), "COLUMNS_NOT_RECOGNIZED");
    }

    /** 추출(PA5) 구현이 필요하다. */
    @Test
    void failedExtractionIsReportedAsAiUnavailableWithoutCountingUsage() throws Exception {
        Member member = newMember();
        ai.fail(ReceiptAnswer.class);

        JsonNode accepted = accepted(member, "receipt.jpg", encode(quadrants(320, 160), "jpg"));

        assertFailed(member, accepted.path("id").asLong(), "AI_UNAVAILABLE");
    }

    /** 추출(PA5) 구현이 필요하다. */
    @Test
    void onlyDuplicateCheckFailureKeepsTheResultAndCountsOnce() throws Exception {
        Member member = newMember();
        insertLedger(member, 12000, "가상식당");
        ai.fail(DuplicateAnswer.class);

        JsonNode accepted = accepted(member, "memo.txt", utf8("12월 1일 행복식당 12000원\n"));
        JsonNode detail = readyDetail(member, accepted.path("id").asLong());

        assertThat(string(detail.path("upload"), "duplicateCheck")).isEqualTo("FAILED");
        assertThat(detail.path("candidates").size()).isEqualTo(1);
        assertThat(string(detail.path("candidates").get(0).path("duplicate"), "status")).isEqualTo("UNCHECKED");
        assertThat(used(member.id())).isEqualTo(1);
    }

    /** 추출(PA5) 구현이 필요하다. */
    @Test
    void noTransactionFoundIsReadyWithZeroCandidatesAndCountsOnce() throws Exception {
        Member member = newMember();
        ai.notTransaction = true;

        JsonNode accepted = accepted(member, "memo.txt", utf8("오늘의 가상 일기\n"));
        long id = accepted.path("id").asLong();
        JsonNode detail = readyDetail(member, id);

        assertThat(detail.path("upload").path("candidateCount").asInt()).isZero();
        assertThat(detail.path("candidates").size()).isZero();
        assertThat(ai.requests).hasSize(1);
        assertThat(used(member.id())).isEqualTo(1);
    }

    // ---- 소유권 ----

    @Test
    void otherMembersLedgersAndCategoriesDoNotAppearForTemplate() throws Exception {
        Member other = newMember();
        insertLedger(other, 12000, "OTHER-MEMO");
        insertCategory(other, "남의분류");
        Member member = newMember();
        insertLedger(member, 13000, "내 거래");

        JsonNode accepted = accepted(member, "template.csv",
                templateCsvOf(expenseRow(12000, "남의분류", "가"), expenseRow(13000, "식비", "나")));
        JsonNode candidates = readyDetail(member, accepted.path("id").asLong()).path("candidates");

        assertThat(candidates.get(0).path("categoryId").isNull()).isTrue();
        assertThat(candidates.get(0).path("duplicate").isNull()).isTrue();
        assertThat(candidates.toString()).doesNotContain("OTHER-MEMO");
        assertThat(ai.requests).isNotEmpty()
                .allMatch(request -> !request.userText().contains("OTHER-MEMO")
                        && !request.userText().contains("남의분류"));
    }

    /** 추출(PA5) 구현이 필요하다. */
    @Test
    void otherMembersLedgersAndCategoriesAreNotSentForExtraction() throws Exception {
        Member other = newMember();
        insertLedger(other, 12000, "OTHER-MEMO");
        insertCategory(other, "남의분류");
        Member member = newMember();
        insertLedger(member, 12000, "내 거래");

        JsonNode accepted = accepted(member, "memo.txt", utf8("12월 1일 행복식당 12000원\n"));
        JsonNode candidates = readyDetail(member, accepted.path("id").asLong()).path("candidates");

        assertThat(candidates.size()).isEqualTo(1);
        assertThat(candidates.get(0).path("duplicate").path("matchCount").asInt()).isEqualTo(1);
        assertThat(candidates.toString()).doesNotContain("OTHER-MEMO");
        assertThat(ai.requests).hasSize(2)
                .allMatch(request -> !request.userText().contains("OTHER-MEMO")
                        && !request.userText().contains("남의분류"));
    }

    // ---- 로그 ----

    /** 추출(PA5) 구현이 필요하다. */
    @Test
    void fileNameContentAndAiAnswersAreNotLogged(CapturedOutput output) throws Exception {
        Member member = newMember();
        insertLedger(member, 12000, "가상식당");
        ai.memo = "MEMO-SECRET";
        ai.reason = "REASON-SECRET";

        JsonNode accepted = accepted(member, "NAME-SECRET.txt", utf8("LINE-SECRET 12000원\n"));
        JsonNode detail = readyDetail(member, accepted.path("id").asLong());

        assertThat(detail.path("candidates").toString()).contains("MEMO-SECRET", "REASON-SECRET");
        assertThat(output.getAll()).contains("ai call ")
                .doesNotContain("NAME-SECRET", "LINE-SECRET", "MEMO-SECRET", "REASON-SECRET");
    }

    @Test
    void unreadableFileLeavesOneWarnLineWithOnlyTheExceptionName(CapturedOutput output) throws Exception {
        Member member = newMember();

        rejected(upload(member, "NAME-SECRET.xlsx", concat(utf8("PK"), utf8("CONTENT-SECRET"))),
                400, "UPLOAD_FILE_UNREADABLE");

        String all = output.getAll();
        assertThat(all.lines().filter(line -> line.contains("upload file unreadable")))
                .singleElement()
                .matches(line -> line.contains("WARN") && Pattern.compile(
                                "upload file unreadable sourceType=SPREADSHEET exception=[A-Za-z0-9_$]+$")
                        .matcher(line).find());
        assertThat(all).doesNotContain("NAME-SECRET", "CONTENT-SECRET", "\tat ", "Caused by");
    }

    // ---- 도움 ----

    private void insertCategory(Member member, String name) {
        jdbc.update("""
                INSERT INTO categories (user_id, type, name, color, icon, sort_order, created_at, updated_at)
                VALUES (?, 'EXPENSE', ?, '#000000', 'TAG', 500, now(), now())
                """, member.id(), name);
    }

    private void assertExtractedFlow(String fileName, byte[] content, String sourceType) throws Exception {
        Member member = newMember();

        JsonNode accepted = accepted(member, fileName, content);

        assertThat(string(accepted, "sourceType")).isEqualTo(sourceType);
        assertThat(string(accepted, "status")).isIn("QUEUED", "PROCESSING");
        JsonNode candidate = assertCandidatesThenSave(member, accepted, 1);
        assertThat(candidate.path("categoryId").asLong()).isEqualTo(categoryId(member, "EXPENSE", "식비"));
        assertThat(candidate.path("categoryRecommended").asBoolean()).isTrue();
        assertThat(used(member.id())).isEqualTo(1);
    }

    /** 처리가 끝나도 저장 전에는 거래와 통계에 없고, 저장하면 생긴다. 첫 후보를 돌려준다. */
    private JsonNode assertCandidatesThenSave(Member member, JsonNode accepted, int count) throws Exception {
        long id = accepted.path("id").asLong();
        JsonNode candidates = readyDetail(member, id).path("candidates");
        assertThat(candidates.size()).isEqualTo(count);
        assertThat(ledgerCount(member)).isZero();
        assertThat(monthlyExpense(member)).isZero();

        saveAll(member, id, candidates);

        assertThat(ledgerCount(member)).isEqualTo(count);
        assertThat(monthlyExpense(member)).isPositive();
        assertThat(row(id)).isNull();
        return candidates.get(0);
    }

    private long monthlyExpense(Member member) throws Exception {
        return getData(member, "/api/statistics/monthly-summary?yearMonth=2026-12").path("expense").asLong();
    }

    private void assertFailed(Member member, long uploadId, String failureCode) {
        awaitStatus(uploadId, "FAILED");
        assertThat(row(uploadId).get("failure_code")).isEqualTo(failureCode);
        assertThat(used(member.id())).isZero();
    }
}
