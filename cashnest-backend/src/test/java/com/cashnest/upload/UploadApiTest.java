package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.category.domain.CategoryType;
import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.DuplicateStatus;
import com.cashnest.upload.dto.UploadResponse;
import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/** API 계약 §8의 목록·후보·취소·버리기. 필수 테스트 (10)~(12)의 조회·취소·버리기. */
class UploadApiTest extends UploadTestSupport {

    private static final String NOT_FOUND_BODY = """
            {"code":"UPLOAD_NOT_FOUND","message":"이미 저장했거나 보관 기간이 지난 결과입니다.","details":[]}""";

    private ResultActions list(Member member) throws Exception {
        return mockMvc.perform(get("/api/uploads").cookie(member.access()));
    }

    private ResultActions detail(Member member, long uploadId) throws Exception {
        return mockMvc.perform(get("/api/uploads/" + uploadId).cookie(member.access()));
    }

    private ResultActions cancel(Member member, long uploadId) throws Exception {
        return mockMvc.perform(csrfPost("/api/uploads/" + uploadId + "/cancel")
                .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN), member.access()));
    }

    private ResultActions discard(Member member, long uploadId) throws Exception {
        return mockMvc.perform(delete("/api/uploads/" + uploadId)
                .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN), member.access())
                .header("X-XSRF-TOKEN", CSRF_TOKEN));
    }

    private static ResultActions expectCode(ResultActions actions, int httpStatus, String code) throws Exception {
        return actions.andExpect(status().is(httpStatus))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.details").isEmpty());
    }

    private long categoryId(long userId, String type) {
        return jdbc.queryForObject("SELECT id FROM categories WHERE user_id = ? AND type = ? "
                + "ORDER BY sort_order, id LIMIT 1", Long.class, userId, type);
    }

    @Test
    @DisplayName("로그인하지 않으면 네 API 모두 401이다")
    void unauthenticatedRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/uploads")).andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
        mockMvc.perform(get("/api/uploads/1")).andExpect(status().isUnauthorized());
        mockMvc.perform(csrfPost("/api/uploads/1/cancel")).andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/uploads/1").cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN))
                .header("X-XSRF-TOKEN", CSRF_TOKEN)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("CSRF 헤더 없는 취소·버리기는 403이고 행이 남는다")
    void changesWithoutCsrfHeaderAreForbidden() throws Exception {
        Member member = newMember();
        long active = insertActive(member.id(), "QUEUED", "TEXT", null);
        long ready = insertReady(member.id());

        mockMvc.perform(post("/api/uploads/" + active + "/cancel").cookie(member.access()))
                .andExpect(status().isForbidden()).andExpect(content().json(FORBIDDEN_BODY, JsonCompareMode.STRICT));
        mockMvc.perform(delete("/api/uploads/" + ready).cookie(member.access()))
                .andExpect(status().isForbidden());

        assertThat(uploadCount(member.id())).isEqualTo(2);
    }

    @Test
    @DisplayName("(11) 다른 회원의 업로드는 조회·취소·버리기가 404이고 행과 사용량이 그대로다")
    void othersUploadsAreNotFound() throws Exception {
        Member owner = newMember();
        Member other = newMember();
        setUsage(owner.id(), TODAY, 1);
        long active = insertActive(owner.id(), "PROCESSING", "TEXT", TODAY);
        long ready = insertReady(owner.id());

        detail(other, ready).andExpect(status().isNotFound())
                .andExpect(content().json(NOT_FOUND_BODY, JsonCompareMode.STRICT));
        expectCode(cancel(other, active), 404, "UPLOAD_NOT_FOUND");
        expectCode(discard(other, ready), 404, "UPLOAD_NOT_FOUND");
        expectCode(discard(other, active), 404, "UPLOAD_NOT_FOUND");
        list(other).andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());

        assertThat(statusOf(active)).isEqualTo("PROCESSING");
        assertThat(statusOf(ready)).isEqualTo("READY");
        assertThat(used(owner.id())).isEqualTo(1);
    }

    @Test
    @DisplayName("(10) 만료된 행은 삭제 전에도 목록에 없고 조회·취소·버리기가 404다")
    void expiredUploadsAreTreatedAsMissing() throws Exception {
        Member member = newMember();
        long ready = insertReady(member.id(), clock.instant(), "[]");
        long failed = insertFailed(member.id(), clock.instant().minusSeconds(1));

        list(member).andExpect(status().isOk()).andExpect(jsonPath("$.data").isEmpty());
        for (long uploadId : List.of(ready, failed)) {
            expectCode(detail(member, uploadId), 404, "UPLOAD_NOT_FOUND");
            expectCode(cancel(member, uploadId), 404, "UPLOAD_NOT_FOUND");
            expectCode(discard(member, uploadId), 404, "UPLOAD_NOT_FOUND");
        }

        assertThat(uploadCount(member.id())).isEqualTo(2);
        expectCode(detail(member, 999_999_999L), 404, "UPLOAD_NOT_FOUND");
    }

    @Test
    @DisplayName("목록은 createdAt, id 내림차순이며 상태에 맞지 않는 값은 null이고 result를 읽지 않는다")
    void listReturnsStatusOfEveryUpload() throws Exception {
        Member member = newMember();
        long failed = insertFailed(member.id(), clock.instant().plus(Duration.ofDays(1)));
        long ready = insertReady(member.id(), clock.instant().plus(Duration.ofDays(3)), "읽으면 실패하는 값");
        long sameTime = insertReady(member.id(), clock.instant().plus(Duration.ofDays(3)), "[]");
        long queued = insertActive(member.id(), "QUEUED", "SPREADSHEET", null);

        String body = list(member).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        List<Number> ids = JsonPath.read(body, "$.data[*].id");
        assertThat(ids).extracting(Number::longValue).containsExactly(queued, sameTime, ready, failed);
        list(member).andExpect(content().json("""
                {"data":[
                  {"id":%d,"fileName":"card.xlsx","sourceType":"SPREADSHEET","status":"QUEUED","failureCode":null,
                   "candidateCount":null,"errorCount":null,"duplicateCount":null,"duplicateCheck":null,
                   "createdAt":"2026-12-29T03:00:00Z","finishedAt":null,"expiresAt":null},
                  {"id":%d,"fileName":"memo.txt","sourceType":"TEXT","status":"READY","failureCode":null,
                   "candidateCount":0,"errorCount":0,"duplicateCount":0,"duplicateCheck":"NOT_NEEDED",
                   "createdAt":"2026-12-25T03:00:00Z","finishedAt":"2026-12-25T03:00:00Z",
                   "expiresAt":"2027-01-01T03:00:00Z"},
                  {"id":%d,"fileName":"memo.txt","sourceType":"TEXT","status":"READY","failureCode":null,
                   "candidateCount":0,"errorCount":0,"duplicateCount":0,"duplicateCheck":"NOT_NEEDED",
                   "createdAt":"2026-12-25T03:00:00Z","finishedAt":"2026-12-25T03:00:00Z",
                   "expiresAt":"2027-01-01T03:00:00Z"},
                  {"id":%d,"fileName":"r.jpg","sourceType":"RECEIPT","status":"FAILED",
                   "failureCode":"PROCESSING_ERROR","candidateCount":null,"errorCount":null,"duplicateCount":null,
                   "duplicateCheck":null,"createdAt":"2026-12-23T03:00:00Z","finishedAt":"2026-12-23T03:00:00Z",
                   "expiresAt":"2026-12-30T03:00:00Z"}
                ]}""".formatted(queued, sameTime, ready, failed), JsonCompareMode.STRICT));
    }

    @Test
    @DisplayName("후보 조회는 저장한 후보를 계약의 모양으로 돌려준다")
    void detailReturnsCandidates() throws Exception {
        Member member = newMember();
        long category = categoryId(member.id(), "EXPENSE");
        UploadResponse accepted = accept(member.id(), aiDraft(immediate(() -> completed(DuplicateCheck.DONE,
                candidate(2, category, CategoryType.EXPENSE), errorCandidate(3),
                duplicateCandidate(4, DuplicateStatus.SUSPECTED)))));
        awaitStatus(accepted.id(), "READY");

        detail(member, accepted.id()).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.upload.id").value(accepted.id()))
                .andExpect(jsonPath("$.data.upload.status").value("READY"))
                .andExpect(jsonPath("$.data.upload.candidateCount").value(3))
                .andExpect(jsonPath("$.data.upload.errorCount").value(1))
                .andExpect(jsonPath("$.data.upload.duplicateCount").value(1))
                .andExpect(content().json("""
                        {"data":{"candidates":[
                          {"rowNumber":2,"type":"EXPENSE","ledgerDate":"2026-12-01","amount":12000,"categoryId":%d,
                           "categoryRecommended":true,"memo":"행복식당","paymentMethod":null,"errors":[],
                           "duplicate":null},
                          {"rowNumber":3,"type":null,"ledgerDate":null,"amount":null,"categoryId":null,
                           "categoryRecommended":false,"memo":null,"paymentMethod":null,
                           "errors":[{"field":"ledgerDate","reason":"날짜로 읽을 수 없습니다."}],"duplicate":null},
                          {"rowNumber":4,"type":"EXPENSE","ledgerDate":"2026-12-01","amount":12000,"categoryId":null,
                           "categoryRecommended":false,"memo":"행복식당","paymentMethod":"카드","errors":[],
                           "duplicate":{"status":"SUSPECTED","reason":"같은 날 같은 금액입니다.","matchCount":1,
                             "matches":[{"source":"LEDGER","rowNumber":null,"ledgerDate":"2026-12-01",
                               "type":"EXPENSE","amount":12000,"memo":"행복식당 점심","categoryName":"식비"}]}}
                        ]}}""".formatted(category), JsonCompareMode.LENIENT));
    }

    @Test
    @DisplayName("(12) 후보가 쓰는 카테고리를 삭제할 수 있고 삭제·유형 불일치·남의 카테고리는 null이 된다")
    void categoriesAreRecheckedOnRead() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long expense = categoryId(member.id(), "EXPENSE");
        long income = categoryId(member.id(), "INCOME");
        long others = categoryId(other.id(), "EXPENSE");
        UploadResponse accepted = accept(member.id(), aiDraft(immediate(() -> completed(DuplicateCheck.DONE,
                candidate(1, expense, CategoryType.EXPENSE), candidate(2, income, CategoryType.EXPENSE),
                candidate(3, others, CategoryType.EXPENSE), candidate(4, income, CategoryType.INCOME)))));
        awaitStatus(accepted.id(), "READY");
        detail(member, accepted.id()).andExpect(jsonPath("$.data.candidates[0].categoryId").value(expense))
                .andExpect(jsonPath("$.data.candidates[3].categoryId").value(income));

        mockMvc.perform(delete("/api/categories/" + expense)
                        .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN), member.access())
                        .header("X-XSRF-TOKEN", CSRF_TOKEN))
                .andExpect(status().isNoContent());

        String body = detail(member, accepted.id()).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        List<Object> ids = JsonPath.read(body, "$.data.candidates[*].categoryId");
        assertThat(ids.subList(0, 3)).containsOnlyNulls();
        assertThat(((Number) ids.get(3)).longValue()).isEqualTo(income);
        List<Boolean> recommended = JsonPath.read(body, "$.data.candidates[*].categoryRecommended");
        assertThat(recommended).containsExactly(false, false, false, true);
    }

    @ParameterizedTest
    @ValueSource(strings = {"QUEUED", "PROCESSING", "FAILED"})
    @DisplayName("READY가 아닌 업로드의 후보 조회는 409 UPLOAD_NOT_READY다")
    void detailOfUnfinishedUploadIsRejected(String state) throws Exception {
        Member member = newMember();
        long uploadId = state.equals("FAILED")
                ? insertFailed(member.id(), clock.instant().plus(Duration.ofDays(1)))
                : insertActive(member.id(), state, "TEXT", null);

        expectCode(detail(member, uploadId), 409, "UPLOAD_NOT_READY");
    }

    @ParameterizedTest
    @ValueSource(strings = {"QUEUED", "PROCESSING"})
    @DisplayName("진행 중은 취소하면 지우고 1회를 돌려주며, 버리기는 409 UPLOAD_IN_PROGRESS다")
    void activeUploadsCanOnlyBeCancelled(String state) throws Exception {
        Member member = newMember();
        setUsage(member.id(), TODAY, 1);
        long uploadId = insertActive(member.id(), state, "TEXT", TODAY);

        expectCode(discard(member, uploadId), 409, "UPLOAD_IN_PROGRESS");
        assertThat(statusOf(uploadId)).isEqualTo(state);
        cancel(member, uploadId).andExpect(status().isNoContent());

        assertThat(row(uploadId)).isNull();
        assertThat(used(member.id())).isZero();
    }

    @Test
    @DisplayName("끝난 업로드는 취소가 409 UPLOAD_ALREADY_FINISHED이고 버리면 사용량을 바꾸지 않고 지운다")
    void finishedUploadsCanOnlyBeDiscarded() throws Exception {
        Member member = newMember();
        setUsage(member.id(), TODAY, 2);
        long ready = insertReady(member.id());
        long failed = insertFailed(member.id(), clock.instant().plus(Duration.ofDays(1)));

        for (long uploadId : List.of(ready, failed)) {
            expectCode(cancel(member, uploadId), 409, "UPLOAD_ALREADY_FINISHED");
            assertThat(row(uploadId)).isNotNull();
            discard(member, uploadId).andExpect(status().isNoContent());
            assertThat(row(uploadId)).isNull();
        }

        assertThat(used(member.id())).isEqualTo(2);
    }

    @Test
    @DisplayName("(사용량 표) 확인 대기를 버려도 1회 그대로다")
    void discardingAReadyUploadKeepsTheUsage() throws Exception {
        Member member = newMember();
        UploadResponse accepted = accept(member.id(),
                aiDraft(immediate(() -> completed(DuplicateCheck.NOT_NEEDED))));
        awaitStatus(accepted.id(), "READY");

        discard(member, accepted.id()).andExpect(status().isNoContent());

        assertThat(used(member.id())).isEqualTo(1);
    }
}
