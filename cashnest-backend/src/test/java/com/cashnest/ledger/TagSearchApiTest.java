package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

/** G7, G8: GET /api/tags autocomplete: values, ownership, order, limit, keyword rules and the same-name first item. */
class TagSearchApiTest extends LedgerSearchTestSupport {

    private static final long BASE = 1_700_000_000L;

    @Test
    void autocompleteWithoutLoginIsUnauthorized() throws Exception {
        getTags(null).andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
    }

    /** G7: usageCount is the link count and lastUsedAt the newest link created_at as UTC ISO-8601. */
    @Test
    void returnsUsageCountAndLastUsedAt() throws Exception {
        Member member = newMember();
        long lunch = insertTag(member.id(), "점심");
        useTag(member, lunch, BASE);
        useTag(member, lunch, BASE + 100);
        useTag(member, lunch, BASE - 1000);

        getTags(member).andExpect(status().isOk()).andExpect(content().json(
                "{\"data\":[{\"id\":" + lunch + ",\"name\":\"점심\",\"usageCount\":3,\"lastUsedAt\":"
                        + quote(Instant.ofEpochSecond(BASE + 100).toString()) + "}]}", JsonCompareMode.STRICT));
    }

    /** G7: tags of other members and tags without any link are not returned. */
    @Test
    void excludesOtherMembersTagsAndTagsWithoutLinks() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long used = insertTag(member.id(), "사용");
        insertTag(member.id(), "미사용");
        useTag(member, used, BASE);
        long othersTag = insertTag(other.id(), "남의태그");
        useTag(other, othersTag, BASE + 500);

        assertThat(tagNames(getTags(member))).containsExactly("사용");
    }

    @Test
    void anotherMembersTagWithTheSameNameIsNotCounted() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long mine = insertTag(member.id(), "점심");
        useTag(member, mine, BASE);
        long theirs = insertTag(other.id(), "점심");
        useTag(other, theirs, BASE + 500);
        useTag(other, theirs, BASE + 600);

        getTags(member).andExpect(content().json(
                "{\"data\":[{\"id\":" + mine + ",\"name\":\"점심\",\"usageCount\":1,\"lastUsedAt\":"
                        + quote(Instant.ofEpochSecond(BASE).toString()) + "}]}", JsonCompareMode.STRICT));
    }

    /** G7: lastUsedAt descending, then id ascending. */
    @Test
    void ordersByLastUsedAtDescThenIdAsc() throws Exception {
        Member member = newMember();
        long oldest = insertTag(member.id(), "oldest");
        long tieFirst = insertTag(member.id(), "tiefirst");
        long tieSecond = insertTag(member.id(), "tiesecond");
        long newest = insertTag(member.id(), "newest");
        useTag(member, oldest, BASE);
        useTag(member, tieSecond, BASE + 50);
        useTag(member, tieFirst, BASE + 50);
        useTag(member, newest, BASE + 90);

        assertThat(tagNames(getTags(member))).containsExactly("newest", "tiefirst", "tiesecond", "oldest");
    }

    /** G7: the order uses the newest link, not the number of links. */
    @Test
    void ordersByTheNewestLinkNotByUsageCount() throws Exception {
        Member member = newMember();
        long often = insertTag(member.id(), "often");
        long recent = insertTag(member.id(), "recent");
        useTag(member, often, BASE);
        useTag(member, often, BASE + 1);
        useTag(member, often, BASE + 2);
        useTag(member, recent, BASE + 10);

        assertThat(tagNames(getTags(member))).containsExactly("recent", "often");
    }

    @Test
    void returnsAtMost20Tags() throws Exception {
        Member member = newMember();
        List<String> expected = new ArrayList<>();
        for (int i = 1; i <= 25; i++) {
            useTag(member, insertTag(member.id(), "tag" + i), BASE + i);
        }
        for (int i = 25; i >= 6; i--) {
            expected.add("tag" + i);
        }

        assertThat(tagNames(getTags(member))).containsExactlyElementsOf(expected);
    }

    @Test
    void keywordMatchesTheNamePrefixIgnoringCase() throws Exception {
        Member member = newMember();
        useTag(member, insertTag(member.id(), "Apple"), BASE);
        useTag(member, insertTag(member.id(), "apricot"), BASE + 10);
        useTag(member, insertTag(member.id(), "banana"), BASE + 20);
        useTag(member, insertTag(member.id(), "pineapple"), BASE + 30);

        assertThat(tagNames(getTags(member, "keyword", "ap"))).containsExactly("apricot", "Apple");
        assertThat(tagNames(getTags(member, "keyword", "AP"))).containsExactly("apricot", "Apple");
        assertThat(tagNames(getTags(member, "keyword", "pple"))).isEmpty();
    }

    @Test
    void keywordIsTrimmedAndNormalizedToNfc() throws Exception {
        Member member = newMember();
        useTag(member, insertTag(member.id(), "점심"), BASE);
        useTag(member, insertTag(member.id(), "저녁"), BASE + 10);
        String decomposed = Normalizer.normalize("점", Normalizer.Form.NFD);
        assertThat(decomposed).isNotEqualTo("점");

        assertThat(tagNames(getTags(member, "keyword", "  점  "))).containsExactly("점심");
        assertThat(tagNames(getTags(member, "keyword", decomposed))).containsExactly("점심");
    }

    @Test
    void keywordOf20CharactersIsAcceptedAnd21IsRejected() throws Exception {
        Member member = newMember();

        getTags(member, "keyword", "a".repeat(20)).andExpect(status().isOk());
        getTags(member, "keyword", "a".repeat(21)).andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("keyword", "검색어는 20자 이하로 입력해주세요."),
                        JsonCompareMode.STRICT));
    }

    /**
     * G8 required: 점심 was used longest ago and 점심1..점심20 are newer. keyword=점심 gives 20 tags, 점심 first,
     * then the newest 19 of the others, and 점심1 (the oldest of the 20) is left out.
     */
    @Test
    void sameNameTagIsFirstEvenWhenItIsTheOldestAndTheListHas20() throws Exception {
        Member member = newMember();
        useTag(member, insertTag(member.id(), "점심"), BASE - 1000);
        for (int i = 1; i <= 20; i++) {
            useTag(member, insertTag(member.id(), "점심" + i), BASE + i * 10L);
        }
        List<String> expected = new ArrayList<>(List.of("점심"));
        for (int i = 20; i >= 2; i--) {
            expected.add("점심" + i);
        }

        List<String> names = tagNames(getTags(member, "keyword", "점심"));

        assertThat(names).hasSize(20).containsExactlyElementsOf(expected).doesNotContain("점심1");
    }

    /** G8: the same tag is not listed twice when it would be first anyway. */
    @Test
    void sameNameTagIsNotListedTwice() throws Exception {
        Member member = newMember();
        useTag(member, insertTag(member.id(), "점심"), BASE + 100);
        useTag(member, insertTag(member.id(), "점심밥"), BASE);
        useTag(member, insertTag(member.id(), "점심2"), BASE + 50);

        assertThat(tagNames(getTags(member, "keyword", "점심"))).containsExactly("점심", "점심2", "점심밥");
    }

    /** G8: the same-name rule ignores case, and the stored form (Lunch) is returned. */
    @Test
    void sameNameTagIgnoresCaseAndKeepsTheStoredName() throws Exception {
        Member member = newMember();
        useTag(member, insertTag(member.id(), "Lunch"), BASE);
        useTag(member, insertTag(member.id(), "lunchbox"), BASE + 100);
        useTag(member, insertTag(member.id(), "lunchtime"), BASE + 200);

        assertThat(tagNames(getTags(member, "keyword", "lunch")))
                .containsExactly("Lunch", "lunchtime", "lunchbox");
        assertThat(tagNames(getTags(member, "keyword", " LUNCH "))).first().isEqualTo("Lunch");
    }

    /** G8: a same-name tag with no link is not put first, and another member's same-name tag does not count. */
    @Test
    void sameNameTagWithoutLinksIsNotFirst() throws Exception {
        Member member = newMember();
        Member other = newMember();
        insertTag(member.id(), "점심");
        useTag(member, insertTag(member.id(), "점심1"), BASE);
        useTag(member, insertTag(member.id(), "점심2"), BASE + 10);
        useTag(other, insertTag(other.id(), "점심"), BASE + 999);

        assertThat(tagNames(getTags(member, "keyword", "점심"))).containsExactly("점심2", "점심1");
    }

    /** G8: no same-name tag means the plain prefix order. */
    @Test
    void withoutASameNameTagThePlainPrefixOrderApplies() throws Exception {
        Member member = newMember();
        useTag(member, insertTag(member.id(), "점심1"), BASE);
        useTag(member, insertTag(member.id(), "점심2"), BASE + 10);

        assertThat(tagNames(getTags(member, "keyword", "점심"))).containsExactly("점심2", "점심1");
    }
}
