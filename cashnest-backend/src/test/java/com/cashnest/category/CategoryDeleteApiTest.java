package com.cashnest.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

/**
 * X1~X5와 데이터 모델 4절 삭제 필수 테스트 1~3(카테고리 쪽, action 쿼리 없음). 실제 ledgers 테이블을 쓰는
 * 테스트(fk_ledgers_category, action, 롤백)는 ledger 패키지({@code CategoryLedgerDeleteApiTest})에 있다.
 * 여기의 probe 테이블은 다른 제약 이름이 CATEGORY_IN_USE로 응답되지 않는지만 확인한다(R3).
 */
class CategoryDeleteApiTest extends CategoryApiTestSupport {

    private static final String PROBE_TABLE = "category_fk_probe";
    private static final String INTERNAL_ERROR_BODY = """
            {"code":"INTERNAL_ERROR","message":"일시적인 오류가 발생했습니다. 잠시 후 다시 시도해주세요.","details":[]}""";

    @AfterEach
    void dropProbeTable() {
        jdbc.execute("DROP TABLE IF EXISTS " + PROBE_TABLE);
    }

    /** X1, 삭제 필수 테스트 2. */
    @Test
    void deletesACategoryWhenTheTypeHasMoreThanOne() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "교통");

        deleteCategory(member, id)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        List<String> expected = DEFAULT_ROWS.stream().filter(row -> !row.startsWith("EXPENSE|교통|")).toList();
        assertThat(rowsOf(member.id())).containsExactlyElementsOf(expected);
    }

    /** X1: 복사된 기본 카테고리도 같은 방식으로 삭제되며, 남은 행의 번호는 다시 매기지 않는다. */
    @Test
    void remainingRowsKeepTheirSortOrder() throws Exception {
        Member member = newMember();

        deleteCategory(member, idOf(member.id(), "INCOME", "월급")).andExpect(status().isNoContent());

        assertThat(rowsOf(member.id()).stream().filter(row -> row.startsWith("INCOME|")).toList()).containsExactly(
                "INCOME|부수입|#14B8A6|BRIEFCASE|2", "INCOME|용돈|#EC4899|HAND_COINS|3",
                "INCOME|금융수입|#22C55E|LANDMARK|4", "INCOME|기타|#6B7280|ELLIPSIS|5");
    }

    /** X1, 삭제 필수 테스트 2: 다른 유형에 무엇이 있든 해당 유형이 두 개 남아 있으면 충분하다. */
    @Test
    void deletesDownToTheLastTwoAndTheOtherTypeDoesNotMatter() throws Exception {
        Member member = newMember();
        keepOnly(member.id(), "INCOME", 2);
        keepOnly(member.id(), "EXPENSE", 1); // 다른 유형은 하나만 남긴다

        deleteCategory(member, idsOf(member.id(), "INCOME").get(0)).andExpect(status().isNoContent());

        assertThat(idsOf(member.id(), "INCOME")).hasSize(1);
        assertThat(idsOf(member.id(), "EXPENSE")).hasSize(1);
    }

    /** X2, 삭제 필수 테스트 1(카테고리 쪽): 유형의 하나뿐인 카테고리는 삭제되지 않는다. */
    @Test
    void lastCategoryOfTheTypeIsNotDeleted() throws Exception {
        Member member = newMember();
        keepOnly(member.id(), "INCOME", 1);
        long onlyIncome = idsOf(member.id(), "INCOME").get(0);

        deleteCategory(member, onlyIncome)
                .andExpect(status().isConflict())
                .andExpect(content().json(CATEGORY_LAST_IN_TYPE_BODY, JsonCompareMode.STRICT));

        assertThat(idsOf(member.id(), "INCOME")).containsExactly(onlyIncome);
        assertThat(idsOf(member.id(), "EXPENSE")).hasSize(12);
    }

    /** X2: 개수는 유형별로 센다. 따라서 지출이 둘 있으면 수입이 없어진 뒤에도 지출 하나는 "마지막"이 아니다. */
    @Test
    void lastCheckCountsOnlyTheSameType() throws Exception {
        Member member = newMember();
        keepOnly(member.id(), "EXPENSE", 2);
        keepOnly(member.id(), "INCOME", 1);

        deleteCategory(member, idsOf(member.id(), "EXPENSE").get(1)).andExpect(status().isNoContent());
        deleteCategory(member, idsOf(member.id(), "EXPENSE").get(0))
                .andExpect(status().isConflict())
                .andExpect(content().json(CATEGORY_LAST_IN_TYPE_BODY, JsonCompareMode.STRICT));

        assertThat(idsOf(member.id(), "EXPENSE")).hasSize(1);
    }

    /** X2: 다른 사용자의 같은 유형 행은 세지 않는다. */
    @Test
    void lastCheckIgnoresOtherMembersRows() throws Exception {
        Member member = newMember();
        newMember(); // 다른 사용자도 수입 카테고리를 가지고 있다
        keepOnly(member.id(), "INCOME", 1);

        deleteCategory(member, idsOf(member.id(), "INCOME").get(0))
                .andExpect(status().isConflict())
                .andExpect(content().json(CATEGORY_LAST_IN_TYPE_BODY, JsonCompareMode.STRICT));
    }

    /** X3, 삭제 필수 테스트 3. */
    @Test
    void unknownIdReturnsNotFound() throws Exception {
        Member member = newMember();

        deleteCategory(member, 999_999_999L)
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));
    }

    /** X3, 삭제 필수 테스트 3: 다른 사용자의 카테고리는 그 사용자의 마지막 카테고리여도 404이며 그대로 남는다. */
    @Test
    void anotherMembersCategoryReturnsNotFoundAndStays() throws Exception {
        Member member = newMember();
        Member other = newMember();
        keepOnly(other.id(), "INCOME", 1);
        long otherIncome = idsOf(other.id(), "INCOME").get(0);
        long otherExpense = idOf(other.id(), "EXPENSE", "식비");

        deleteCategory(member, otherIncome)
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));
        deleteCategory(member, otherExpense)
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(idsOf(other.id(), "INCOME")).containsExactly(otherIncome);
        assertThat(idsOf(other.id(), "EXPENSE")).hasSize(12);
        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /** X5 */
    @Test
    void missingAccessTokenReturnsUnauthorized() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "교통");

        deleteCategory(null, id)
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /** X5 */
    @Test
    void missingCsrfReturnsForbidden() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "교통");

        withoutCsrf(delete("/api/categories/" + id), member)
                .andExpect(status().isForbidden())
                .andExpect(content().json(FORBIDDEN_BODY, JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /**
     * R3(회귀 방지): 다른 제약 이름의 foreign key 위반은 CATEGORY_IN_USE가 아니다. 다시 던져져
     * 공통 handler가 500 INTERNAL_ERROR로 응답하고, 카테고리는 그대로 남는다.
     */
    @Test
    void foreignKeyViolationOfAnotherConstraintIsNotCategoryInUse() throws Exception {
        Member member = newMember();
        long referenced = idOf(member.id(), "EXPENSE", "식비");
        jdbc.execute("CREATE TABLE " + PROBE_TABLE + " (id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY, "
                + "category_id BIGINT NOT NULL, "
                + "CONSTRAINT fk_probe_other FOREIGN KEY (category_id) REFERENCES categories(id))");
        jdbc.update("INSERT INTO " + PROBE_TABLE + " (category_id) VALUES (?)", referenced);

        deleteCategory(member, referenced)
                .andExpect(status().isInternalServerError())
                .andExpect(content().json(INTERNAL_ERROR_BODY, JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + PROBE_TABLE, Integer.class)).isEqualTo(1);
    }
}
