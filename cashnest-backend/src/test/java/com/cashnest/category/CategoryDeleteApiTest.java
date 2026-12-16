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
 * X1 to X5 and data model section 4 delete required tests 1 to 3 (without the transaction-count API).
 * Section 4 delete required test 1 is checked for the category side only: the transaction action query is not
 * accepted in this topic.
 */
class CategoryDeleteApiTest extends CategoryApiTestSupport {

    private static final String PROBE_TABLE = "category_fk_probe";
    private static final String INTERNAL_ERROR_BODY = """
            {"code":"INTERNAL_ERROR","message":"일시적인 오류가 발생했습니다. 잠시 후 다시 시도해주세요.","details":[]}""";

    @AfterEach
    void dropProbeTable() {
        jdbc.execute("DROP TABLE IF EXISTS " + PROBE_TABLE);
    }

    /** X1, delete required test 2. */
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

    /** X1: a copied default category is deleted the same way, and the remaining rows are not renumbered. */
    @Test
    void remainingRowsKeepTheirSortOrder() throws Exception {
        Member member = newMember();

        deleteCategory(member, idOf(member.id(), "INCOME", "월급")).andExpect(status().isNoContent());

        assertThat(rowsOf(member.id()).stream().filter(row -> row.startsWith("INCOME|")).toList()).containsExactly(
                "INCOME|부수입|#14B8A6|BRIEFCASE|2", "INCOME|용돈|#EC4899|HAND_COINS|3",
                "INCOME|금융수입|#22C55E|LANDMARK|4", "INCOME|기타|#6B7280|ELLIPSIS|5");
    }

    /** X1, delete required test 2: two left of the type is enough, whatever the other type has. */
    @Test
    void deletesDownToTheLastTwoAndTheOtherTypeDoesNotMatter() throws Exception {
        Member member = newMember();
        keepOnly(member.id(), "INCOME", 2);
        keepOnly(member.id(), "EXPENSE", 1); // the other type is down to one

        deleteCategory(member, idsOf(member.id(), "INCOME").get(0)).andExpect(status().isNoContent());

        assertThat(idsOf(member.id(), "INCOME")).hasSize(1);
        assertThat(idsOf(member.id(), "EXPENSE")).hasSize(1);
    }

    /** X2, delete required test 1 (category side): the only category of a type is kept. */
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

    /** X2: the count is per type, so one expense is not "the last" when two exist, even after the income is gone. */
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

    /** X2: another member's rows of the type are not counted. */
    @Test
    void lastCheckIgnoresOtherMembersRows() throws Exception {
        Member member = newMember();
        newMember(); // another member also has income categories
        keepOnly(member.id(), "INCOME", 1);

        deleteCategory(member, idsOf(member.id(), "INCOME").get(0))
                .andExpect(status().isConflict())
                .andExpect(content().json(CATEGORY_LAST_IN_TYPE_BODY, JsonCompareMode.STRICT));
    }

    /** X3, delete required test 3. */
    @Test
    void unknownIdReturnsNotFound() throws Exception {
        Member member = newMember();

        deleteCategory(member, 999_999_999L)
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));
    }

    /** X3, delete required test 3: another member's category is 404 and stays, even when it is that member's last. */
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
     * X4 (PL decision): the transactions table does not exist yet, so a probe table is created in the test with the
     * constraint name the service must recognise (fk_transactions_category). A category with another one of its type
     * is referenced, the delete flush violates the constraint, and the service answers 409 CATEGORY_IN_USE.
     */
    @Test
    void foreignKeyViolationOnDeleteBecomesCategoryInUse() throws Exception {
        Member member = newMember();
        long referenced = idOf(member.id(), "EXPENSE", "식비");
        jdbc.execute("CREATE TABLE " + PROBE_TABLE + " (id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY, "
                + "category_id BIGINT NOT NULL, "
                + "CONSTRAINT fk_transactions_category FOREIGN KEY (category_id) REFERENCES categories(id))");
        jdbc.update("INSERT INTO " + PROBE_TABLE + " (category_id) VALUES (?)", referenced);

        deleteCategory(member, referenced)
                .andExpect(status().isConflict())
                .andExpect(content().json(CATEGORY_IN_USE_BODY, JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + PROBE_TABLE, Integer.class)).isEqualTo(1);
    }

    /**
     * R3 (regression guard): a foreign key violation of another constraint name is not CATEGORY_IN_USE. It is
     * rethrown and answered by the common handler as 500 INTERNAL_ERROR, and the category stays.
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

    /** X4: a category that nothing references is still deleted while the probe table exists. */
    @Test
    void unreferencedCategoryIsDeletedWhileTheProbeTableExists() throws Exception {
        Member member = newMember();
        long referenced = idOf(member.id(), "EXPENSE", "식비");
        long free = idOf(member.id(), "EXPENSE", "교통");
        jdbc.execute("CREATE TABLE " + PROBE_TABLE + " (id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY, "
                + "category_id BIGINT NOT NULL, "
                + "CONSTRAINT fk_transactions_category FOREIGN KEY (category_id) REFERENCES categories(id))");
        jdbc.update("INSERT INTO " + PROBE_TABLE + " (category_id) VALUES (?)", referenced);

        deleteCategory(member, free).andExpect(status().isNoContent());

        assertThat(idsOf(member.id(), "EXPENSE")).hasSize(11).contains(referenced).doesNotContain(free);
    }
}
