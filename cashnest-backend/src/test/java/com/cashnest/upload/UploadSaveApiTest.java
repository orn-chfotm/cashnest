package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;

/** API 계약 §8의 저장 {@code POST /api/uploads/{id}/ledgers}. 필수 테스트 (8), (9), (11)의 저장 부분. */
@ExtendWith(OutputCaptureExtension.class)
class UploadSaveApiTest extends UploadSaveTestSupport {

    private static final String INVALID_INPUT_MESSAGE = "입력값을 확인해주세요.";
    private static final String NOT_FOUND_BODY = """
            {"code":"UPLOAD_NOT_FOUND","message":"이미 저장했거나 보관 기간이 지난 결과입니다.","details":[]}""";
    private static final String NOT_READY_BODY = """
            {"code":"UPLOAD_NOT_READY","message":"아직 확인할 수 있는 결과가 없습니다.","details":[]}""";
    private static final String BAD_REQUEST_BODY = """
            {"code":"BAD_REQUEST","message":"잘못된 요청입니다.","details":[]}""";
    private static final long NO_SUCH_ID = 999_999_999L;

    private static String savedBody(int count) {
        return "{\"data\":{\"savedCount\":" + count + "}}";
    }

    // ---- 성공

    @Test
    @DisplayName("(8) 1건을 저장하면 201이고 업로드가 지워지며 값이 그대로 저장된다")
    void savesOneItemAndDeletesTheUpload() throws Exception {
        Member member = newMember();
        long food = foodOf(member);
        long uploadId = insertReady(member.id());
        long otherUpload = insertReady(member.id());

        save(member, uploadId, body(item(food)))
                .andExpect(status().isCreated())
                .andExpect(content().json(savedBody(1), JsonCompareMode.STRICT));

        assertThat(ledgerRows(member.id())).containsExactly("EXPENSE|12000|2026-12-01|점심|카드|" + food);
        assertThat(row(uploadId)).isNull();
        assertThat(row(otherUpload)).as("다른 업로드").isNotNull();
    }

    @Test
    @DisplayName("지출과 수입을 함께 저장하고 메모·결제수단의 공백을 정리한다")
    void savesSeveralItemsWithNormalizedText() throws Exception {
        Member member = newMember();
        long food = foodOf(member);
        long salary = categoryId(member.id(), "INCOME", "월급");
        long uploadId = insertReady(member.id());
        Map<String, String> blank = with(with(item(food), "memo", quote("   ")), "paymentMethod", quote(""));
        Map<String, String> padded = with(with(item(food), "memo", quote("  저녁 ")), "paymentMethod", quote(" 현금 "));
        Map<String, String> omitted = with(with(item(salary), "memo", null), "paymentMethod", "null");
        omitted = with(omitted, "type", quote("INCOME"));

        save(member, uploadId, body(blank, padded, omitted))
                .andExpect(status().isCreated())
                .andExpect(content().json(savedBody(3), JsonCompareMode.STRICT));

        assertThat(ledgerRows(member.id())).containsExactlyInAnyOrder(
                "EXPENSE|12000|2026-12-01|<null>|<null>|" + food,
                "EXPENSE|12000|2026-12-01|저녁|현금|" + food,
                "INCOME|12000|2026-12-01|<null>|<null>|" + salary);
    }

    @Test
    @DisplayName("경계값(금액 1원·100억 원, 거래일 처음·끝, 메모 200자, 결제수단 30자)은 저장된다")
    void savesBoundaryValues() throws Exception {
        Member member = newMember();
        long food = foodOf(member);
        long uploadId = insertReady(member.id());
        String memo = "가".repeat(200);
        String payment = "나".repeat(30);
        Map<String, String> low = with(with(item(food), "amount", "1"), "ledgerDate", quote("2000-01-01"));
        Map<String, String> high = with(with(item(food), "amount", "10000000000"), "ledgerDate", quote("2099-12-31"));
        high = with(with(high, "memo", quote(memo)), "paymentMethod", quote(payment));

        save(member, uploadId, body(low, high)).andExpect(status().isCreated());

        assertThat(ledgerRows(member.id())).containsExactlyInAnyOrder(
                "EXPENSE|1|2000-01-01|점심|카드|" + food,
                "EXPENSE|10000000000|2099-12-31|" + memo + "|" + payment + "|" + food);
    }

    @Test
    @DisplayName("(9) 1,000건을 30초 안에 저장하고 1,000건 모두 저장된다")
    void savesOneThousandItems() throws Exception {
        Member member = newMember();
        long food = foodOf(member);
        long uploadId = insertReady(member.id());
        List<Map<String, String>> items = new ArrayList<>();
        for (int i = 1; i <= 1000; i++) {
            items.add(with(item(food), "amount", String.valueOf(i)));
        }

        long started = System.nanoTime();
        save(member, uploadId, body(items))
                .andExpect(status().isCreated())
                .andExpect(content().json(savedBody(1000), JsonCompareMode.STRICT));

        assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(Duration.ofSeconds(30));
        assertThat(ledgerCount(member.id())).isEqualTo(1000);
        assertThat(jdbc.queryForObject("SELECT sum(amount) FROM ledgers WHERE user_id = ?", Long.class, member.id()))
                .isEqualTo(500_500L);
        assertThat(row(uploadId)).isNull();
    }

    @Test
    @DisplayName("저장해도 태그와 태그 연결이 생기지 않고, 항목의 tags는 모르는 필드처럼 버린다")
    void savingCreatesNoTags() throws Exception {
        Member member = newMember();
        long food = foodOf(member);
        long uploadId = insertReady(member.id());

        save(member, uploadId, body(
                with(item(food), "tags", "[\"점심\",\"회사\"]"),
                with(item(food), "tags", "[\"!!\"]")))
                .andExpect(status().isCreated())
                .andExpect(content().json(savedBody(2), JsonCompareMode.STRICT));

        assertThat(jdbc.queryForObject("SELECT count(*) FROM tags WHERE user_id = ?", Integer.class, member.id()))
                .isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ledger_tags lt JOIN ledgers l ON l.id = lt.ledger_id "
                + "WHERE l.user_id = ?", Integer.class, member.id())).isZero();
    }

    @Test
    @DisplayName("저장해도 AI 사용량은 바뀌지 않는다")
    void savingDoesNotChangeAiUsage() throws Exception {
        Member member = newMember();
        long uploadId = insertReady(member.id());
        setUsage(member.id(), TODAY, 3);

        save(member, uploadId, body(item(foodOf(member)))).andExpect(status().isCreated());

        assertThat(usageRows(member.id())).containsExactly(TODAY + "|3");
    }

    // ---- 요청 값

    static Stream<Arguments> wrongItemCounts() {
        String one = json(item(1));
        return Stream.of(
                Arguments.of("{\"items\":[]}", "등록할 거래가 없습니다."),
                Arguments.of("{}", "등록할 거래가 없습니다."),
                Arguments.of("{\"items\":null}", "등록할 거래가 없습니다."),
                Arguments.of("{\"items\":[" + String.join(",", Collections.nCopies(1001, one)) + "]}",
                        "한 번에 1000건까지 등록할 수 있습니다."));
    }

    @ParameterizedTest
    @MethodSource("wrongItemCounts")
    @DisplayName("(9) 0건·items 없음·1,001건은 400 INVALID_INPUT이고 field는 items다")
    void wrongItemCountIsRejected(String requestBody, String reason) throws Exception {
        Member member = newMember();
        long uploadId = insertReady(member.id());
        Map<String, Object> before = row(uploadId);

        List<String> details = errorDetails(save(member, uploadId, requestBody),
                400, "INVALID_INPUT", INVALID_INPUT_MESSAGE);

        assertThat(details).containsExactly("items|" + reason);
        assertNothingSaved(member, uploadId, before);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1})
    @DisplayName("null 항목은 500이 아니라 400 INVALID_INPUT이고 그 위치를 가리킨다")
    void nullItemIsRejected(int position) throws Exception {
        Member member = newMember();
        long uploadId = insertReady(member.id());
        Map<String, Object> before = row(uploadId);
        List<String> items = new ArrayList<>(List.of(json(item(foodOf(member)))));
        items.add(position, "null");

        List<String> details = errorDetails(save(member, uploadId, "{\"items\":[" + String.join(",", items) + "]}"),
                400, "INVALID_INPUT", INVALID_INPUT_MESSAGE);

        assertThat(details).singleElement().asString().startsWith("items[" + position + "]|");
        assertNothingSaved(member, uploadId, before);
    }

    static Stream<Arguments> invalidValues() {
        String amountRequired = "금액을 입력해주세요.";
        String range = "거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.";
        return Stream.of(
                Arguments.of("type", null, "type", "거래 유형을 선택해주세요."),
                Arguments.of("categoryId", "null", "categoryId", "카테고리를 선택해주세요."),
                Arguments.of("amount", null, "amount", amountRequired),
                Arguments.of("amount", "0", "amount", "금액은 0원보다 커야 합니다."),
                Arguments.of("amount", "10000000001", "amount", "금액은 100억 원 이하로 입력해주세요."),
                Arguments.of("ledgerDate", "null", "ledgerDate", "거래일을 입력해주세요."),
                Arguments.of("ledgerDate", "\"1999-12-31\"", "ledgerDateInRange", range),
                Arguments.of("ledgerDate", "\"2100-01-01\"", "ledgerDateInRange", range),
                Arguments.of("memo", "\"" + "a".repeat(201) + "\"", "memo", "메모는 200자 이하로 입력해주세요."),
                Arguments.of("paymentMethod", "\"" + "a".repeat(31) + "\"", "paymentMethod",
                        "결제수단은 30자 이하로 입력해주세요."));
    }

    @ParameterizedTest(name = "{0}={1}")
    @MethodSource("invalidValues")
    @DisplayName("규칙을 어긴 항목은 400이고 items[위치].필드를 가리키며 아무것도 저장하지 않는다")
    void invalidItemValueIsRejected(String field, String rawJson, String errorField, String reason) throws Exception {
        Member member = newMember();
        long food = foodOf(member);
        long uploadId = insertReady(member.id());
        Map<String, Object> before = row(uploadId);
        Map<String, String> ok = item(food);

        List<String> details = errorDetails(save(member, uploadId, body(ok, ok, ok, with(ok, field, rawJson))),
                400, "INVALID_INPUT", INVALID_INPUT_MESSAGE);

        assertThat(details).containsExactly("items[3]." + errorField + "|" + reason);
        assertNothingSaved(member, uploadId, before);
    }

    @Test
    @DisplayName("값이 틀린 항목이 여러 개면 모두 details에 있다")
    void allInvalidItemsAreReported() throws Exception {
        Member member = newMember();
        long food = foodOf(member);
        long uploadId = insertReady(member.id());

        List<String> details = errorDetails(save(member, uploadId, body(
                        with(item(food), "amount", "0"), item(food), with(item(food), "categoryId", null))),
                400, "INVALID_INPUT", INVALID_INPUT_MESSAGE);

        assertThat(details).containsExactlyInAnyOrder(
                "items[0].amount|금액은 0원보다 커야 합니다.",
                "items[2].categoryId|카테고리를 선택해주세요.");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"items\":[{\"type\":\"EXPENSE\",\"ledgerDate\":\"2026-13-01\"}]}",
            "{\"items\":[{\"type\":\"EXPENSE\",\"ledgerDate\":\"12월 1일\"}]}",
            "{\"items\":[{\"type\":\"SAVING\"}]}",
            "{\"items\":[{\"amount\":1.5}]}",
            "{\"items\":{}}",
            "{\"items\":["
    })
    @DisplayName("읽을 수 없는 본문(날짜 형식, enum 값, 소수 금액)은 400 BAD_REQUEST이고 details가 비어 있다")
    void unreadableBodyIsBadRequest(String requestBody) throws Exception {
        Member member = newMember();
        long uploadId = insertReady(member.id());
        Map<String, Object> before = row(uploadId);

        save(member, uploadId, requestBody)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(BAD_REQUEST_BODY, JsonCompareMode.STRICT));

        assertNothingSaved(member, uploadId, before);
    }

    // ---- 카테고리

    @Test
    @DisplayName("(8) 다른 회원의 카테고리와 없는 카테고리가 섞이면 404이고 그 행이 모두 details에 있다")
    void missingAndForeignCategoriesAreAllReported() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long food = foodOf(member);
        long foreign = foodOf(other);
        long uploadId = insertReady(member.id());
        Map<String, Object> before = row(uploadId);

        List<String> details = errorDetails(save(member, uploadId,
                        body(item(food), item(foreign), item(food), item(NO_SUCH_ID), item(foreign))),
                404, "CATEGORY_NOT_FOUND", CATEGORY_NOT_FOUND_MESSAGE);

        assertThat(details).containsExactlyInAnyOrder(
                "items[1].categoryId|" + CATEGORY_NOT_FOUND_MESSAGE,
                "items[3].categoryId|" + CATEGORY_NOT_FOUND_MESSAGE,
                "items[4].categoryId|" + CATEGORY_NOT_FOUND_MESSAGE);
        assertNothingSaved(member, uploadId, before);
        assertThat(ledgerCount(other.id())).isZero();
    }

    @Test
    @DisplayName("카테고리와 거래의 유형이 다르면 400이고 해당 행이 모두 details에 있다")
    void typeMismatchesAreAllReported() throws Exception {
        Member member = newMember();
        long food = foodOf(member);
        long salary = categoryId(member.id(), "INCOME", "월급");
        long uploadId = insertReady(member.id());
        Map<String, Object> before = row(uploadId);

        List<String> details = errorDetails(save(member, uploadId, body(
                        item(salary), item(food), with(item(food), "type", quote("INCOME")))),
                400, "LEDGER_CATEGORY_TYPE_MISMATCH", TYPE_MISMATCH_MESSAGE);

        assertThat(details).containsExactlyInAnyOrder(
                "items[0].categoryId|" + TYPE_MISMATCH_MESSAGE,
                "items[2].categoryId|" + TYPE_MISMATCH_MESSAGE);
        assertNothingSaved(member, uploadId, before);
    }

    @Test
    @DisplayName("없는 카테고리와 유형 불일치가 섞이면 404가 먼저이고 details에는 없는 행만 있다")
    void missingCategoryIsCheckedBeforeType() throws Exception {
        Member member = newMember();
        long salary = categoryId(member.id(), "INCOME", "월급");
        long uploadId = insertReady(member.id());
        Map<String, Object> before = row(uploadId);

        List<String> details = errorDetails(save(member, uploadId, body(item(salary), item(NO_SUCH_ID))),
                404, "CATEGORY_NOT_FOUND", CATEGORY_NOT_FOUND_MESSAGE);

        assertThat(details).containsExactly("items[1].categoryId|" + CATEGORY_NOT_FOUND_MESSAGE);
        assertNothingSaved(member, uploadId, before);
    }

    // ---- 검사 순서

    @Test
    @DisplayName("값 오류와 없는 업로드가 겹치면 400이다")
    void valuesAreCheckedBeforeTheUpload() throws Exception {
        Member member = newMember();

        List<String> details = errorDetails(
                save(member, NO_SUCH_ID, body(with(item(NO_SUCH_ID), "amount", "0"))),
                400, "INVALID_INPUT", INVALID_INPUT_MESSAGE);

        assertThat(details).containsExactly("items[0].amount|금액은 0원보다 커야 합니다.");
    }

    @Test
    @DisplayName("없는 업로드와 없는 카테고리가 겹치면 UPLOAD_NOT_FOUND다")
    void uploadExistenceIsCheckedBeforeCategories() throws Exception {
        Member member = newMember();

        save(member, NO_SUCH_ID, body(item(NO_SUCH_ID)))
                .andExpect(status().isNotFound())
                .andExpect(content().json(NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerCount(member.id())).isZero();
    }

    @Test
    @DisplayName("READY가 아닌 업로드와 없는 카테고리가 겹치면 UPLOAD_NOT_READY다")
    void uploadStatusIsCheckedBeforeCategories() throws Exception {
        Member member = newMember();
        long uploadId = insertActive(member.id(), "QUEUED", "TEXT", null);
        Map<String, Object> before = row(uploadId);

        save(member, uploadId, body(item(NO_SUCH_ID)))
                .andExpect(status().isConflict())
                .andExpect(content().json(NOT_READY_BODY, JsonCompareMode.STRICT));

        assertNothingSaved(member, uploadId, before);
    }

    // ---- 업로드 상태

    @Test
    @DisplayName("(11) 다른 회원의 업로드와 없는 id는 404이고 그 업로드는 그대로다")
    void foreignOrMissingUploadIsNotFound() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long foreign = insertReady(other.id());
        Map<String, Object> before = row(foreign);

        for (long uploadId : new long[] {foreign, NO_SUCH_ID}) {
            save(member, uploadId, body(item(foodOf(member))))
                    .andExpect(status().isNotFound())
                    .andExpect(content().json(NOT_FOUND_BODY, JsonCompareMode.STRICT));
        }

        assertNothingSaved(member, foreign, before);
        assertThat(ledgerCount(other.id())).isZero();
    }

    @ParameterizedTest
    @ValueSource(longs = {0, 1})
    @DisplayName("보관 기간이 끝난 업로드는 404이고 거래가 생기지 않는다")
    void expiredUploadIsNotFound(long secondsAgo) throws Exception {
        Member member = newMember();
        long uploadId = insertReady(member.id(), clock.instant().minusSeconds(secondsAgo), "[]");
        Map<String, Object> before = row(uploadId);

        save(member, uploadId, body(item(foodOf(member))))
                .andExpect(status().isNotFound())
                .andExpect(content().json(NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertNothingSaved(member, uploadId, before);
    }

    @ParameterizedTest
    @ValueSource(strings = {"QUEUED", "PROCESSING", "FAILED"})
    @DisplayName("READY가 아닌 업로드는 409 UPLOAD_NOT_READY이고 그대로다")
    void uploadThatIsNotReadyIsConflict(String status) throws Exception {
        Member member = newMember();
        long uploadId = "FAILED".equals(status)
                ? insertFailed(member.id(), clock.instant().plus(Duration.ofDays(7)))
                : insertActive(member.id(), status, "TEXT", null);
        Map<String, Object> before = row(uploadId);

        save(member, uploadId, body(item(foodOf(member))))
                .andExpect(status().isConflict())
                .andExpect(content().json(NOT_READY_BODY, JsonCompareMode.STRICT));

        assertNothingSaved(member, uploadId, before);
    }

    @Test
    @DisplayName("저장한 업로드를 다시 저장하면 404이고 거래는 한 번만 생긴다")
    void savingAgainIsNotFound() throws Exception {
        Member member = newMember();
        long uploadId = insertReady(member.id());
        String request = body(item(foodOf(member)));

        save(member, uploadId, request).andExpect(status().isCreated());
        save(member, uploadId, request)
                .andExpect(status().isNotFound())
                .andExpect(content().json(NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerCount(member.id())).isEqualTo(1);
    }

    // ---- 인증·CSRF

    @Test
    @DisplayName("로그인하지 않으면 401이다")
    void unauthenticatedSaveIsRejected() throws Exception {
        Member member = newMember();
        long uploadId = insertReady(member.id());
        Map<String, Object> before = row(uploadId);

        mockMvc.perform(csrfPost("/api/uploads/" + uploadId + "/ledgers")
                        .contentType(MediaType.APPLICATION_JSON).content(body(item(foodOf(member)))))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));

        assertNothingSaved(member, uploadId, before);
    }

    @Test
    @DisplayName("CSRF 헤더가 없으면 403이고 아무것도 저장하지 않는다")
    void saveWithoutCsrfHeaderIsForbidden() throws Exception {
        Member member = newMember();
        long uploadId = insertReady(member.id());
        Map<String, Object> before = row(uploadId);

        mockMvc.perform(post("/api/uploads/" + uploadId + "/ledgers").cookie(member.access())
                        .contentType(MediaType.APPLICATION_JSON).content(body(item(foodOf(member)))))
                .andExpect(status().isForbidden())
                .andExpect(content().json(FORBIDDEN_BODY, JsonCompareMode.STRICT));

        assertNothingSaved(member, uploadId, before);
    }

    // ---- 로그

    @Test
    @DisplayName("저장에 성공하거나 실패해도 메모와 결제수단이 로그에 남지 않는다")
    void memoAndPaymentMethodAreNotLogged(CapturedOutput output) throws Exception {
        Member member = newMember();
        long food = foodOf(member);
        long uploadId = insertReady(member.id());
        Map<String, String> secret = with(with(item(food), "memo", quote("비밀메모표식")),
                "paymentMethod", quote("비밀카드표식"));

        save(member, uploadId, body(with(secret, "amount", "0"))).andExpect(status().isBadRequest());
        save(member, uploadId, body(with(secret, "categoryId", String.valueOf(NO_SUCH_ID))))
                .andExpect(status().isNotFound());
        save(member, uploadId, body(with(secret, "type", quote("INCOME")))).andExpect(status().isBadRequest());
        save(member, uploadId, body(secret)).andExpect(status().isCreated());
        save(member, uploadId, body(secret)).andExpect(status().isNotFound());

        assertThat(output.getAll()).doesNotContain("비밀메모표식", "비밀카드표식");
    }
}
