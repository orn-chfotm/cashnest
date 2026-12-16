package com.cashnest.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/** P1 to P5, data model section 4 required tests 6, 8, 10, 11. */
class CategoryCreateApiTest extends CategoryApiTestSupport {

    private long createdId(Member member, String name) {
        return jdbc.queryForObject("SELECT max(id) FROM categories WHERE user_id = ? AND name = ?",
                Long.class, member.id(), name);
    }

    @Test
    void createsTheRowAndReturnsTheContractShape() throws Exception {
        Member member = newMember();

        ResultActions result = postCategory(member, validCreateBody());

        long id = createdId(member, "배달");
        result.andExpect(status().isCreated())
                .andExpect(content().json("{\"data\":" + itemJson(id, "EXPENSE", "배달", "RED", "PIZZA") + "}",
                        JsonCompareMode.STRICT));
        assertThat(rowsOf(member.id())).contains("EXPENSE|배달|RED|PIZZA|13");
    }

    /** P1: the name is stored without leading and trailing spaces. */
    @Test
    void nameIsTrimmedBeforeSaving() throws Exception {
        Member member = newMember();

        ResultActions result = postCategory(member, createBody("EXPENSE", "  배달  ", "RED", "PIZZA"));

        long id = createdId(member, "배달");
        result.andExpect(status().isCreated())
                .andExpect(content().json("{\"data\":" + itemJson(id, "EXPENSE", "배달", "RED", "PIZZA") + "}",
                        JsonCompareMode.STRICT));
    }

    /** P2, required test 8: max sort_order of the member and type + 1. */
    @Test
    void newCategoryGoesAfterTheLastOfItsType() throws Exception {
        Member member = newMember();

        postCategory(member, createBody("EXPENSE", "배달", "RED", "PIZZA")).andExpect(status().isCreated());
        postCategory(member, createBody("INCOME", "이자", "GREEN", "COINS")).andExpect(status().isCreated());

        List<String> rows = rowsOf(member.id());
        assertThat(rows).contains("EXPENSE|배달|RED|PIZZA|13", "INCOME|이자|GREEN|COINS|6");
    }

    /** P2: the max is taken over the rows of the member, not the gaps (deleted rows do not renumber). */
    @Test
    void sortOrderIsMaxPlusOneEvenWithGaps() throws Exception {
        Member member = newMember();
        jdbc.update("DELETE FROM categories WHERE id = ?", idOf(member.id(), "EXPENSE", "교통"));
        jdbc.update("UPDATE categories SET sort_order = 40 WHERE id = ?", idOf(member.id(), "EXPENSE", "기타"));

        postCategory(member, createBody("EXPENSE", "배달", "RED", "PIZZA")).andExpect(status().isCreated());

        assertThat(rowsOf(member.id())).contains("EXPENSE|배달|RED|PIZZA|41");
    }

    /** P2: the first category of a type gets 1. */
    @Test
    void firstCategoryOfATypeGetsSortOrderOne() throws Exception {
        Member member = newMember();
        jdbc.update("DELETE FROM categories WHERE user_id = ? AND type = 'INCOME'", member.id());

        postCategory(member, createBody("INCOME", "이자", "GREEN", "COINS")).andExpect(status().isCreated());

        assertThat(rowsOf(member.id()).stream().filter(row -> row.startsWith("INCOME|")).toList())
                .containsExactly("INCOME|이자|GREEN|COINS|1");
    }

    /** P2: another member's categories do not count. */
    @Test
    void sortOrderIgnoresOtherMembers() throws Exception {
        Member member = newMember();
        Member other = newMember();
        insertRow(other.id(), "EXPENSE", "다른회원", "RED", "TAG", 500);

        postCategory(member, createBody("EXPENSE", "배달", "RED", "PIZZA")).andExpect(status().isCreated());

        assertThat(rowsOf(member.id())).contains("EXPENSE|배달|RED|PIZZA|13");
    }

    /** P3, required test 6: the name of a copied default category can be used again. */
    @Test
    void sameNameAsAnExistingCategoryOfTheTypeIsCreated() throws Exception {
        Member member = newMember();

        postCategory(member, createBody("EXPENSE", "식비", "RED", "PIZZA")).andExpect(status().isCreated());

        assertThat(rowsOf(member.id())).contains("EXPENSE|식비|ORANGE|UTENSILS|1", "EXPENSE|식비|RED|PIZZA|13");
    }

    /** P3, required test 11: name, color and icon all the same, twice. */
    @Test
    void identicalCategoryCanBeCreatedTwice() throws Exception {
        Member member = newMember();

        postCategory(member, validCreateBody()).andExpect(status().isCreated());
        postCategory(member, validCreateBody()).andExpect(status().isCreated());

        assertThat(rowsOf(member.id())).contains("EXPENSE|배달|RED|PIZZA|13", "EXPENSE|배달|RED|PIZZA|14");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 20})
    void nameOfOneAndTwentyCharactersIsAccepted(int length) throws Exception {
        Member member = newMember();
        String name = "가".repeat(length);

        postCategory(member, createBody("INCOME", name, "RED", "TAG")).andExpect(status().isCreated());

        assertThat(rowsOf(member.id())).contains("INCOME|" + name + "|RED|TAG|6");
    }

    @Test
    void nameOfTwentyOneCharactersIsRejected() throws Exception {
        Member member = newMember();

        postCategory(member, createBody("EXPENSE", "가".repeat(21), "RED", "TAG"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(
                        invalidInputBody("name", "카테고리 이름은 20자 이하로 입력해주세요."), JsonCompareMode.STRICT));

        assertThat(countOf(member.id())).isEqualTo(17);
    }

    /** P4: 22 characters with the surrounding spaces, 20 after trimming. */
    @Test
    void twentyTwoCharactersWithSurroundingSpacesIsAcceptedAndTrimmed() throws Exception {
        Member member = newMember();

        postCategory(member, createBody("EXPENSE", " " + "가".repeat(20) + " ", "RED", "TAG"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("가".repeat(20)));

        assertThat(rowsOf(member.id())).contains("EXPENSE|" + "가".repeat(20) + "|RED|TAG|13");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "     "})
    void blankNameIsRejected(String name) throws Exception {
        Member member = newMember();

        postCategory(member, createBody("EXPENSE", name, "RED", "TAG"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("name", "카테고리 이름을 입력해주세요."), JsonCompareMode.STRICT));

        assertThat(countOf(member.id())).isEqualTo(17);
    }

    @Test
    void missingNameIsRejected() throws Exception {
        Member member = newMember();

        postCategory(member, "{\"type\":\"EXPENSE\",\"color\":\"RED\",\"icon\":\"TAG\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("name", "카테고리 이름을 입력해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void missingTypeIsRejected() throws Exception {
        Member member = newMember();

        postCategory(member, "{\"name\":\"배달\",\"color\":\"RED\",\"icon\":\"TAG\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("type", "카테고리 유형을 선택해주세요."), JsonCompareMode.STRICT));

        assertThat(countOf(member.id())).isEqualTo(17);
    }

    @Test
    void missingColorIsRejected() throws Exception {
        Member member = newMember();

        postCategory(member, "{\"type\":\"EXPENSE\",\"name\":\"배달\",\"icon\":\"TAG\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("color", "색상을 선택해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void missingIconIsRejected() throws Exception {
        Member member = newMember();

        postCategory(member, "{\"type\":\"EXPENSE\",\"name\":\"배달\",\"color\":\"RED\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("icon", "아이콘을 선택해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void emptyObjectReportsEveryRequiredField() throws Exception {
        Member member = newMember();

        postCategory(member, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.message").value("입력값을 확인해주세요."))
                .andExpect(jsonPath("$.details.length()").value(4))
                .andExpect(jsonPath("$.details[?(@.field=='type')].reason").value("카테고리 유형을 선택해주세요."))
                .andExpect(jsonPath("$.details[?(@.field=='name')].reason").value("카테고리 이름을 입력해주세요."))
                .andExpect(jsonPath("$.details[?(@.field=='color')].reason").value("색상을 선택해주세요."))
                .andExpect(jsonPath("$.details[?(@.field=='icon')].reason").value("아이콘을 선택해주세요."));
    }

    /** P5, required test 10: values outside the fixed lists are BAD_REQUEST without details; no row is added. */
    @ParameterizedTest
    @ValueSource(strings = {
            "{\"type\":\"SAVING\",\"name\":\"배달\",\"color\":\"RED\",\"icon\":\"PIZZA\"}",
            "{\"type\":\"EXPENSE\",\"name\":\"배달\",\"color\":\"MAGENTA\",\"icon\":\"PIZZA\"}",
            "{\"type\":\"EXPENSE\",\"name\":\"배달\",\"color\":\"RED\",\"icon\":\"ROCKET\"}",
            "{\"type\":\"EXPENSE\",\"name\":\"배달\",\"color\":\"RED\",\"icon\":\"PIZZA\"",
            "not json"})
    void valueOutsideTheListsOrUnreadableJsonIsBadRequest(String body) throws Exception {
        Member member = newMember();

        postCategory(member, body)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(BAD_REQUEST_BODY, JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    @Test
    void missingAccessTokenReturnsUnauthorized() throws Exception {
        postCategory(null, validCreateBody())
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }

    @Test
    void missingCsrfReturnsForbidden() throws Exception {
        Member member = newMember();

        withoutCsrf(post("/api/categories"), member)
                .andExpect(status().isForbidden())
                .andExpect(content().json(FORBIDDEN_BODY, JsonCompareMode.STRICT));

        assertThat(countOf(member.id())).isEqualTo(17);
    }
}
