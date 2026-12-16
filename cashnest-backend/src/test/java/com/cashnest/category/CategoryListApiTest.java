package com.cashnest.category;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

/** G1 to G4, data model section 4 required test 7 (list part). */
class CategoryListApiTest extends CategoryApiTestSupport {

    private static final List<String> EXPENSE_ROWS = DEFAULT_ROWS.subList(0, 12);
    private static final List<String> INCOME_ROWS = DEFAULT_ROWS.subList(12, 17);

    @Test
    void withoutTypeReturnsExpenseFirstThenIncome() throws Exception {
        Member member = newMember();
        List<Long> ids = new ArrayList<>(idsOf(member.id(), "EXPENSE"));
        ids.addAll(idsOf(member.id(), "INCOME"));

        getCategories(member, "")
                .andExpect(status().isOk())
                .andExpect(content().json(listJson(ids, DEFAULT_ROWS), JsonCompareMode.STRICT));
    }

    @Test
    void typeExpenseReturnsOnlyTheTwelveExpenseCategories() throws Exception {
        Member member = newMember();

        getCategories(member, "?type=EXPENSE")
                .andExpect(status().isOk())
                .andExpect(content().json(
                        listJson(idsOf(member.id(), "EXPENSE"), EXPENSE_ROWS), JsonCompareMode.STRICT));
    }

    @Test
    void typeIncomeReturnsOnlyTheFiveIncomeCategories() throws Exception {
        Member member = newMember();

        getCategories(member, "?type=INCOME")
                .andExpect(status().isOk())
                .andExpect(content().json(
                        listJson(idsOf(member.id(), "INCOME"), INCOME_ROWS), JsonCompareMode.STRICT));
    }

    /** G2: sort_order ascending, ties by id ascending (a row inserted later with a lower sort_order comes first). */
    @Test
    void orderIsSortOrderThenId() throws Exception {
        Member member = newMember();
        long lowest = insertRow(member.id(), "INCOME", "맨앞", "#EF4444", "TAG", 0);
        long tieWithThird = insertRow(member.id(), "INCOME", "용돈동순위", "#EF4444", "TAG", 3);
        List<Long> base = idsOf(member.id(), "INCOME");
        // base order by (sort_order, id): lowest, 월급, 부수입, 용돈, 용돈동순위, 금융수입, 기타
        List<Long> expectedIds = List.of(lowest, base.get(1), base.get(2), base.get(3), tieWithThird,
                base.get(5), base.get(6));
        List<String> expectedRows = List.of("INCOME|맨앞|#EF4444|TAG|0", INCOME_ROWS.get(0), INCOME_ROWS.get(1),
                INCOME_ROWS.get(2), "INCOME|용돈동순위|#EF4444|TAG|3", INCOME_ROWS.get(3), INCOME_ROWS.get(4));

        getCategories(member, "?type=INCOME")
                .andExpect(status().isOk())
                .andExpect(content().json(listJson(expectedIds, expectedRows), JsonCompareMode.STRICT));
    }

    @Test
    void otherMembersCategoriesAreNotListed() throws Exception {
        Member first = newMember();
        Member second = newMember();
        jdbc.update("UPDATE categories SET name = '내것' WHERE id = ?", idsOf(first.id(), "EXPENSE").get(0));

        getCategories(second, "?type=EXPENSE")
                .andExpect(status().isOk())
                .andExpect(content().json(
                        listJson(idsOf(second.id(), "EXPENSE"), EXPENSE_ROWS), JsonCompareMode.STRICT));
    }

    @Test
    void unknownTypeValueGivesInvalidInputWithDetails() throws Exception {
        Member member = newMember();

        getCategories(member, "?type=SAVING")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("type", "형식이 올바르지 않습니다."), JsonCompareMode.STRICT));
    }

    @Test
    void missingAccessTokenReturnsUnauthorized() throws Exception {
        getCategories(null, "")
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }
}
