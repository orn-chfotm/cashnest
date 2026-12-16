package com.cashnest.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.json.JsonCompareMode;

/** U1 to U4, data model section 4 required tests 5, 7, 10. */
class CategoryUpdateApiTest extends CategoryApiTestSupport {

    /** U2, required test 5: a copied default category can be changed (name, color and icon). */
    @Test
    void copiedDefaultCategoryCanBeChanged() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        putCategory(member, id, updateBody("외식", "#EF4444", "PIZZA"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"data\":" + itemJson(id, "EXPENSE", "외식", "#EF4444", "PIZZA") + "}",
                        JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).contains("EXPENSE|외식|#EF4444|PIZZA|1")
                .doesNotContain("EXPENSE|식비|#F97316|UTENSILS|1");
        assertThat(countOf(member.id())).isEqualTo(17);
    }

    @Test
    void nameIsTrimmedBeforeSaving() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "INCOME", "월급");

        putCategory(member, id, updateBody("  급여  ", "#3B82F6", "WALLET"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("급여"));

        assertThat(rowsOf(member.id())).contains("INCOME|급여|#3B82F6|WALLET|1");
    }

    /** U1: the type and the sort_order do not change; a type sent in the body is ignored. */
    @Test
    void typeAndSortOrderStayTheSame() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "교통");

        putCategory(member, id,
                "{\"type\":\"INCOME\",\"name\":\"버스\",\"color\":\"#0EA5E9\",\"icon\":\"TRAIN\"}")
                .andExpect(status().isOk())
                .andExpect(content().json("{\"data\":" + itemJson(id, "EXPENSE", "버스", "#0EA5E9", "TRAIN") + "}",
                        JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).contains("EXPENSE|버스|#0EA5E9|TRAIN|3");
    }

    /** The new name may equal another category's name. */
    @Test
    void renamingToAnExistingNameIsAllowed() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "교통");

        putCategory(member, id, updateBody("식비", "#F97316", "UTENSILS")).andExpect(status().isOk());

        assertThat(rowsOf(member.id())).contains("EXPENSE|식비|#F97316|UTENSILS|1", "EXPENSE|식비|#F97316|UTENSILS|3");
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 20})
    void nameOfOneAndTwentyCharactersIsAccepted(int length) throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");
        String name = "가".repeat(length);

        putCategory(member, id, updateBody(name, "#EF4444", "TAG")).andExpect(status().isOk());

        assertThat(rowsOf(member.id())).contains("EXPENSE|" + name + "|#EF4444|TAG|1");
    }

    @Test
    void twentyTwoCharactersWithSurroundingSpacesIsAcceptedAndTrimmed() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        putCategory(member, id, updateBody(" " + "가".repeat(20) + " ", "#EF4444", "TAG"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("가".repeat(20)));
    }

    @Test
    void nameOfTwentyOneCharactersIsRejectedAndTheRowIsUnchanged() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        putCategory(member, id, updateBody("가".repeat(21), "#EF4444", "TAG"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(
                        invalidInputBody("name", "카테고리 이름은 20자 이하로 입력해주세요."), JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "     "})
    void blankNameIsRejectedAndTheRowIsUnchanged(String name) throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        putCategory(member, id, updateBody(name, "#EF4444", "TAG"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("name", "카테고리 이름을 입력해주세요."), JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    @Test
    void missingColorIsRejected() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        putCategory(member, id, "{\"name\":\"외식\",\"icon\":\"TAG\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("color", "색상을 선택해주세요."), JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    @Test
    void missingIconIsRejected() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        putCategory(member, id, "{\"name\":\"외식\",\"color\":\"#EF4444\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("icon", "아이콘을 선택해주세요."), JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /** Required test 10: color or icon outside the fixed lists, or unreadable JSON: BAD_REQUEST and no change. */
    @ParameterizedTest
    @ValueSource(strings = {
            "{\"name\":\"외식\",\"color\":\"#EF4444\",\"icon\":\"ROCKET\"}",
            "{\"name\":\"외식\",\"color\":\"#EF4444\",\"icon\":\"TAG\"",
            "not json"})
    void valueOutsideTheListsOrUnreadableJsonIsBadRequestAndTheRowIsUnchanged(String body) throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        putCategory(member, id, body)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(BAD_REQUEST_BODY, JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /** P7, required test 10: a color that is not #RRGGBB (including the old codes) is INVALID_INPUT on color. */
    @ParameterizedTest
    @ValueSource(strings = {"#FFF", "red", "RED", "#GGGGGG", "#A1B2C3FF"})
    void malformedColorIsRejectedAndTheRowIsUnchanged(String color) throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        putCategory(member, id, updateBody("외식", color, "TAG"))
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("color", "색상 형식이 올바르지 않습니다."), JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /** P7, Q8-a: an empty color reports the color field with the select message (details count not asserted). */
    @Test
    void emptyColorIsRejectedAndTheRowIsUnchanged() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        putCategory(member, id, updateBody("외식", "", "TAG"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.details[?(@.field=='color')].reason").value(
                        org.hamcrest.Matchers.hasItem("색상을 선택해주세요.")));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /** P6, required test 12: lower case and surrounding spaces are normalized to upper case #RRGGBB. */
    @ParameterizedTest
    @ValueSource(strings = {"#a1b2c3|#A1B2C3", " #ef4444 |#EF4444"})
    void colorIsNormalizedBeforeSaving(String pair) throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");
        String[] p = pair.split("\\|");

        putCategory(member, id, updateBody("외식", p[0], "TAG"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"data\":" + itemJson(id, "EXPENSE", "외식", p[1], "TAG") + "}",
                        JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).contains("EXPENSE|외식|" + p[1] + "|TAG|1");
    }

    /** P8: colors outside the palette are accepted. */
    @ParameterizedTest
    @ValueSource(strings = {"#7A3E9D", "#FFFFFF", "#000000"})
    void colorOutsideThePaletteIsAccepted(String color) throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        putCategory(member, id, updateBody("외식", color, "TAG")).andExpect(status().isOk());

        assertThat(rowsOf(member.id())).contains("EXPENSE|외식|" + color + "|TAG|1");
    }

    /** U3, required test 7. */
    @Test
    void unknownIdReturnsNotFound() throws Exception {
        Member member = newMember();

        putCategory(member, 999_999_999L, updateBody("외식", "#EF4444", "TAG"))
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));
    }

    /** U3, required test 7: another member's category looks like a missing one and stays unchanged. */
    @Test
    void anotherMembersCategoryReturnsNotFoundAndStaysUnchanged() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long otherId = idOf(other.id(), "EXPENSE", "식비");

        putCategory(member, otherId, updateBody("외식", "#EF4444", "TAG"))
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(rowsOf(other.id())).containsExactlyElementsOf(DEFAULT_ROWS);
        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /** U4 */
    @Test
    void missingAccessTokenReturnsUnauthorized() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        putCategory(null, id, updateBody("외식", "#EF4444", "TAG"))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /** U4 */
    @Test
    void missingCsrfReturnsForbidden() throws Exception {
        Member member = newMember();
        long id = idOf(member.id(), "EXPENSE", "식비");

        withoutCsrf(put("/api/categories/" + id), member)
                .andExpect(status().isForbidden())
                .andExpect(content().json(FORBIDDEN_BODY, JsonCompareMode.STRICT));

        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
    }
}
