package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.SHEET_LIMIT;
import static com.cashnest.upload.file.UploadFileFixtures.concat;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import jakarta.servlet.http.Cookie;
import java.util.ArrayList;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import tools.jackson.databind.JsonNode;

/** 접수 API의 거절 순서와 인증, 템플릿의 카테고리 확인. */
class UploadReceiveApiTest extends UploadFlowTestSupport {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @AfterEach
    void stopStatistics() {
        statistics().setStatisticsEnabled(false);
    }

    // ---- 인증과 요청 형식 ----

    @Test
    void uploadWithoutCsrfHeaderIsForbidden() throws Exception {
        Member member = newMember();

        mockMvc.perform(multipart("/api/uploads")
                        .file(new MockMultipartFile("file", "memo.txt", "text/plain", utf8("가상 1000원")))
                        .cookie(member.access()))
                .andExpect(status().isForbidden())
                .andExpect(content().json(FORBIDDEN_BODY));
    }

    @Test
    void uploadWithoutLoginIsUnauthorized() throws Exception {
        mockMvc.perform(multipart("/api/uploads")
                        .file(new MockMultipartFile("file", "memo.txt", "text/plain", utf8("가상 1000원")))
                        .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN))
                        .header("X-XSRF-TOKEN", CSRF_TOKEN))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY));
    }

    @Test
    void requestWithoutFilePartIsBadRequest() throws Exception {
        Member member = newMember();

        rejected(mockMvc.perform(multipart("/api/uploads")
                        .file(new MockMultipartFile("other", "memo.txt", "text/plain", utf8("가상 1000원")))
                        .cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN), member.access())
                        .header("X-XSRF-TOKEN", CSRF_TOKEN)),
                400, "BAD_REQUEST");

        assertThat(uploadCount(member.id())).isZero();
    }

    // ---- 열 수 제한 ----

    @Test
    void tooManyColumnsAreRejectedWithoutSideEffects() throws Exception {
        Member member = newMember();
        byte[] file = utf8("가\n" + ",".repeat(100) + "값\n");

        rejected(upload(member, "wide.csv", file), 400, "UPLOAD_COLUMN_LIMIT_EXCEEDED");
        upload(member, "wide.csv", file).andExpect(content().json(
                "{\"message\":\"열은 100개까지 올릴 수 있습니다. 필요한 열만 남겨 다시 올려주세요.\"}"));

        assertThat(uploadCount(member.id())).isZero();
        assertThat(used(member.id())).isZero();
    }

    // ---- 거절 순서 ----

    @Test
    void readingErrorsComeBeforeTheInProgressConflict() throws Exception {
        Member member = newMember();
        accept(member.id(), aiDraft(gated()));

        rejected(upload(member, "big.csv", new byte[SHEET_LIMIT + 1]), 413, "FILE_TOO_LARGE");
        rejected(upload(member, "a.pdf", utf8("x")), 400, "UPLOAD_FILE_TYPE_UNSUPPORTED");
        rejected(upload(member, "a.xlsx", concat(utf8("PK"), utf8("broken"))), 400, "UPLOAD_FILE_UNREADABLE");
        rejected(upload(member, "a.txt", utf8("\n\n")), 400, "UPLOAD_NO_ROWS");
        rejected(upload(member, "memo.txt", utf8("가상 1000원")), 409, "UPLOAD_IN_PROGRESS");
        rejected(upload(member, "t.csv", templateCsvOf(expenseRow(1000, "식비", "점심"))), 409,
                "UPLOAD_IN_PROGRESS");

        assertThat(uploadCount(member.id())).isEqualTo(1);
        assertThat(used(member.id())).isEqualTo(1);
    }

    @Test
    void reviewLimitComesAfterReadingErrorsAndBeforeTheUsageLimit() throws Exception {
        Member member = newMember();
        for (int i = 0; i < 10; i++) {
            insertReady(member.id());
        }
        setUsage(member.id(), TODAY, 20);

        rejected(upload(member, "a.pdf", utf8("x")), 400, "UPLOAD_FILE_TYPE_UNSUPPORTED");
        rejected(upload(member, "memo.txt", utf8("가상 1000원")), 409, "UPLOAD_REVIEW_LIMIT_EXCEEDED");
        rejected(upload(member, "t.csv", templateCsvOf(expenseRow(1000, "식비", "점심"))), 409,
                "UPLOAD_REVIEW_LIMIT_EXCEEDED");

        assertThat(uploadCount(member.id())).isEqualTo(10);
        assertThat(used(member.id())).isEqualTo(20);
    }

    // ---- 템플릿의 카테고리 ----

    @Test
    void templateCategoryNameIsResolvedAmongMyCategoriesOfTheSameType() throws Exception {
        Member member = newMember();
        insertCategory(member, "EXPENSE", "간식", 900);
        long first = insertCategory(member, "EXPENSE", "간식", 800);
        insertCategory(member, "INCOME", "수입전용", 900);

        JsonNode accepted = accepted(member, "t.csv", templateCsvOf(
                expenseRow(1001, "간식", "a"),
                expenseRow(1002, "수입전용", "b"),
                expenseRow(1003, "커피", "c"),
                expenseRow(1004, "", "d"),
                "2026-12-01,이체,1005,없는분류,e,카드"));
        JsonNode candidates = getData(member, "/api/uploads/" + accepted.path("id").asLong()).path("candidates");

        assertThat(accepted.path("errorCount").asInt()).isEqualTo(4);
        assertThat(candidates.get(0).path("categoryId").asLong()).isEqualTo(first);
        assertThat(candidates.get(0).path("categoryRecommended").asBoolean()).isFalse();
        assertThat(candidates.get(0).path("errors").size()).isZero();
        assertThat(errorsOf(candidates.get(1)))
                .containsExactly(tuple("categoryId", "'수입전용'은 내 카테고리에 없습니다."));
        assertThat(errorsOf(candidates.get(2)))
                .containsExactly(tuple("categoryId", "'커피'는 내 카테고리에 없습니다."));
        assertThat(errorsOf(candidates.get(3))).containsExactly(tuple("categoryId", "카테고리를 선택해주세요."));
        assertThat(errorsOf(candidates.get(4))).extracting(error -> error.toList().get(0)).containsExactly("type");
        for (int i = 1; i < 5; i++) {
            assertThat(candidates.get(i).path("categoryId").isNull()).isTrue();
        }
    }

    @Test
    void thousandRowTemplateDoesNotQueryPerRow() throws Exception {
        Member member = newMember();
        Statistics statistics = statistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        accepted(member, "few.csv", distinctRows(2));
        long queriesForFew = statistics.getPrepareStatementCount();
        statistics.clear();
        JsonNode many = accepted(member, "many.csv", distinctRows(1000));
        long queriesForMany = statistics.getPrepareStatementCount();

        assertThat(many.path("candidateCount").asInt()).isEqualTo(1000);
        assertThat(many.path("errorCount").asInt()).isZero();
        assertThat(queriesForMany).isEqualTo(queriesForFew);
    }

    // ---- 도움 ----

    private static List<org.assertj.core.groups.Tuple> errorsOf(JsonNode candidate) {
        List<org.assertj.core.groups.Tuple> errors = new ArrayList<>();
        candidate.path("errors").forEach(e -> errors.add(tuple(string(e, "field"), string(e, "reason"))));
        return errors;
    }

    /** 서로 비슷하지 않도록 금액이 모두 다른 템플릿. */
    private static byte[] distinctRows(int count) {
        List<String> rows = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            rows.add(expenseRow(1000 + i, "식비", "점심"));
        }
        return templateCsvOf(rows.toArray(String[]::new));
    }

    private long insertCategory(Member member, String type, String name, int sortOrder) {
        return jdbc.queryForObject("""
                INSERT INTO categories (user_id, type, name, color, icon, sort_order, created_at, updated_at)
                VALUES (?, ?, ?, '#000000', 'TAG', ?, now(), now()) RETURNING id
                """, Long.class, member.id(), type, name, sortOrder);
    }

    private Statistics statistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }
}
