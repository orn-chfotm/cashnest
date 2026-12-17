package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

/** G2: tag messages, the element field name tags[n], and the limits of 10 tags and 20 characters. */
class LedgerTagValidationApiTest extends LedgerApiTestSupport {

    private static final String PATTERN_REASON = "태그는 한글, 영문, 숫자만 입력할 수 있습니다.";

    private void rejects(Member member, String tagsJson, String field, String reason) throws Exception {
        long category = idOf(member.id(), "EXPENSE", "식비");
        postLedger(member, Body.valid(category).with("tags", tagsJson).json())
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody(field, reason), JsonCompareMode.STRICT));
    }

    private static String distinctTags(int count) {
        List<String> names = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            names.add("태그" + i);
        }
        return Body.tags(names.toArray(new String[0]));
    }

    /** 11 tags are rejected, 10 are accepted, and a duplicate that is removed before the check does not count. */
    @Test
    void tenTagsAreTheLimitAfterRemovingDuplicates() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        rejects(member, distinctTags(11), "tags", "태그는 10개까지 입력할 수 있습니다.");
        assertThat(ledgerCountOf(member.id())).isZero();

        postLedger(member, Body.valid(category).with("tags", distinctTags(10)).json()).andExpect(status().isCreated());
        String elevenWithADuplicate = distinctTags(10).replace("]", ",\"태그1\"]");
        postLedger(member, Body.valid(category).with("tags", elevenWithADuplicate).json())
                .andExpect(status().isCreated());

        assertThat(ledgerCountOf(member.id())).isEqualTo(2);
        assertThat(tagCountOf(member.id())).isEqualTo(10);
    }

    /** An empty or blank tag fails the not-blank rule (the pattern rule may add its own detail). */
    @Test
    void emptyAndBlankTagsAreRejectedWithTheNotBlankMessage() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        for (String blank : List.of("", "   ")) {
            postLedger(member, Body.valid(category).with("tags", Body.tags("정상", blank)).json())
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                    .andExpect(jsonPath("$.details[?(@.field == 'tags[1]' && @.reason == '태그를 입력해주세요.')]")
                            .isNotEmpty());
        }
        assertThat(ledgerCountOf(member.id())).isZero();
        assertThat(tagCountOf(member.id())).isZero();
    }

    @Test
    void tagLengthBoundary() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        rejects(member, Body.tags("가".repeat(21)), "tags[0]", "태그는 20자 이하로 입력해주세요.");
        assertThat(ledgerCountOf(member.id())).isZero();

        postLedger(member, Body.valid(category).with("tags", Body.tags("가".repeat(20))).json())
                .andExpect(status().isCreated());
        postLedger(member, Body.valid(category).with("tags", Body.tags(" " + "나".repeat(20) + " ")).json())
                .andExpect(status().isCreated());

        assertThat(tagNamesOf(member.id())).containsExactly("가".repeat(20), "나".repeat(20));
    }

    /** Spaces inside, symbols and jamo-only text are rejected with the pattern message, field = element position. */
    @Test
    void tagCharactersAreLimitedToHangulLettersAndDigits() throws Exception {
        Member member = newMember();

        rejects(member, Body.tags("a b"), "tags[0]", PATTERN_REASON);
        rejects(member, Body.tags("a_b"), "tags[0]", PATTERN_REASON);
        rejects(member, Body.tags("#점심"), "tags[0]", PATTERN_REASON);
        rejects(member, Body.tags("ㅋㅋ"), "tags[0]", PATTERN_REASON);
        rejects(member, Body.tags("정상", "ㅋㅋ"), "tags[1]", PATTERN_REASON);

        assertThat(ledgerCountOf(member.id())).isZero();
        assertThat(tagCountOf(member.id())).isZero();
    }

    /** One invalid tag stops the whole request: valid tags beside it are not created. */
    @Test
    void invalidRequestCreatesNoTags() throws Exception {
        Member member = newMember();

        rejects(member, Body.tags("정상", "a b"), "tags[1]", PATTERN_REASON);

        assertThat(tagCountOf(member.id())).isZero();
    }
}
