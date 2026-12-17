package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/** G1, G3, G4, G5 and the tag order of L1: how tags are normalized, found or created, replaced and removed. */
class LedgerTagApiTest extends LedgerApiTestSupport {

    /** L1 order decision: tags are sorted by Java String order (code units): Lunch, apple, 점심. */
    @Test
    void responseTagsAreInCodeUnitOrder() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        ResultActions result = postLedger(member, Body.valid(category).with("tags", Body.tags("점심", "apple", "Lunch"))
                .json());

        result.andExpect(status().isCreated());
        result.andExpect(content().json(ledgerJson(ledgerIdsOf(member.id()).get(0), "EXPENSE", 12000, "2026-12-01",
                category, "식비", "#F97316", "UTENSILS", "점심", "카드",
                tagsJson(tagIdOf(member.id(), "Lunch"), "Lunch", tagIdOf(member.id(), "apple"), "apple",
                        tagIdOf(member.id(), "점심"), "점심")), JsonCompareMode.STRICT));
    }

    /** G1: spaces are removed and a case-insensitive duplicate keeps only the first spelling. */
    @Test
    void tagsAreTrimmedAndCaseInsensitiveDuplicatesKeepTheFirst() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        postLedger(member, Body.valid(category).with("tags", Body.tags(" 점심 ", "Lunch", "lunch", "LUNCH")).json())
                .andExpect(status().isCreated());

        assertThat(tagNamesOf(member.id())).containsExactly("Lunch", "점심");
        assertThat(linkedTagNames(ledgerIdsOf(member.id()).get(0))).containsExactly("Lunch", "점심");
    }

    /** G1: a decomposed (NFD) Hangul tag is stored as the composed (NFC) tag. */
    @Test
    void tagsAreNormalizedToNfc() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        String decomposed = "점심"; // the syllables of the composed 점심

        postLedger(member, Body.valid(category).with("tags", Body.tags(decomposed)).json())
                .andExpect(status().isCreated());
        postLedger(member, Body.valid(category).with("tags", Body.tags("점심")).json())
                .andExpect(status().isCreated());

        assertThat(tagNamesOf(member.id())).containsExactly("점심");
    }

    /** G1: tags missing, null or empty all mean no tags. */
    @Test
    void missingNullAndEmptyTagsMeanNoTags() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        postLedger(member, Body.valid(category).without("tags").json()).andExpect(status().isCreated());
        postLedger(member, Body.valid(category).with("tags", "null").json()).andExpect(status().isCreated());
        postLedger(member, Body.valid(category).with("tags", "[]").json()).andExpect(status().isCreated());

        assertThat(ledgerCountOf(member.id())).isEqualTo(3);
        assertThat(tagCountOf(member.id())).isZero();
    }

    /** G3: an existing tag of the member is reused as stored, whatever letter case was typed. */
    @Test
    void existingTagIsReusedWithItsStoredSpelling() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long existing = insertTag(member.id(), "Lunch");

        ResultActions result = postLedger(member, Body.valid(category).with("tags", Body.tags("lunch")).json());

        result.andExpect(status().isCreated());
        result.andExpect(content().json(ledgerJson(ledgerIdsOf(member.id()).get(0), "EXPENSE", 12000, "2026-12-01",
                category, "식비", "#F97316", "UTENSILS", "점심", "카드", tagsJson(existing, "Lunch")),
                JsonCompareMode.STRICT));
        assertThat(tagNamesOf(member.id())).containsExactly("Lunch");
    }

    /** G3: the same tag is shared by two ledgers of a member. */
    @Test
    void twoLedgersShareOneTag() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        postLedger(member, Body.valid(category).with("tags", Body.tags("회식")).json()).andExpect(status().isCreated());
        postLedger(member, Body.valid(category).with("tags", Body.tags("회식")).json()).andExpect(status().isCreated());

        assertThat(tagNamesOf(member.id())).containsExactly("회식");
        for (long ledger : ledgerIdsOf(member.id())) {
            assertThat(linkedTagNames(ledger)).containsExactly("회식");
        }
    }

    /** G3: another member's tag of the same name is neither used nor changed. */
    @Test
    void anotherMembersTagIsNotUsed() throws Exception {
        Member member = newMember();
        Member other = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long othersTag = insertTag(other.id(), "Lunch");

        postLedger(member, Body.valid(category).with("tags", Body.tags("lunch")).json()).andExpect(status().isCreated());

        assertThat(tagNamesOf(member.id())).containsExactly("lunch");
        assertThat(tagIdOf(member.id(), "lunch")).isNotEqualTo(othersTag);
        assertThat(tagNamesOf(other.id())).containsExactly("Lunch");
        assertThat(tagCountOf(other.id())).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ledger_tags WHERE tag_id = ?", Integer.class, othersTag))
                .isZero();
    }

    /**
     * G4: PUT replaces the tags. The tag that stays keeps its ledger_tags row (same id, same created_at), a removed
     * tag loses only its link, a new tag gets a link. Tag rows are never deleted.
     */
    @Test
    void putReplacesTagsAndKeepsTheLinkOfARemainingTag() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 5000, "2026-11-30", "원래", "현금");
        long removed = insertTag(member.id(), "빠질태그");
        long kept = insertTag(member.id(), "Stay");
        long keptLink = insertLink(ledger, kept, OLD_LINK_EPOCH);
        insertLink(ledger, removed, OLD_LINK_EPOCH);

        // "stay" is the kept tag typed in another letter case, "새태그" is new
        ResultActions result = putLedger(member, ledger, Body.valid(category).with("tags", Body.tags("stay", "새태그")).json());

        result.andExpect(status().isOk());
        long added = tagIdOf(member.id(), "새태그");
        result.andExpect(content().json(ledgerJson(ledger, "EXPENSE", 12000, "2026-12-01", category, "식비",
                "#F97316", "UTENSILS", "점심", "카드", tagsJson(kept, "Stay", added, "새태그")), JsonCompareMode.STRICT));
        Map<Long, String> links = linksOf(ledger);
        assertThat(links).containsOnlyKeys(kept, added);
        assertThat(links.get(kept)).isEqualTo(keptLink + "|" + OLD_LINK_EPOCH);
        assertThat(tagNamesOf(member.id())).containsExactly("Stay", "빠질태그", "새태그");
    }

    /** G4: PUT with no tags (missing or empty) removes every link and keeps the tag rows. */
    @Test
    void putWithoutTagsRemovesEveryLinkAndKeepsTheTags() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 5000, "2026-11-30", "원래", "현금");
        insertLink(ledger, insertTag(member.id(), "하나"), OLD_LINK_EPOCH);
        insertLink(ledger, insertTag(member.id(), "둘"), OLD_LINK_EPOCH);

        putLedger(member, ledger, Body.valid(category).without("tags").json()).andExpect(status().isOk());

        assertThat(linkCountOf(ledger)).isZero();
        assertThat(tagNamesOf(member.id())).containsExactly("둘", "하나");
    }

    /** G4: PUT with the same tags changes no link at all. */
    @Test
    void putWithTheSameTagsKeepsEveryLink() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 5000, "2026-11-30", "원래", "현금");
        insertLink(ledger, insertTag(member.id(), "하나"), OLD_LINK_EPOCH);
        insertLink(ledger, insertTag(member.id(), "둘"), OLD_LINK_EPOCH);
        Map<Long, String> before = linksOf(ledger);

        putLedger(member, ledger, Body.valid(category).with("tags", Body.tags("둘", "하나")).json())
                .andExpect(status().isOk());

        assertThat(linksOf(ledger)).isEqualTo(before);
    }

    /** G5: deleting a ledger deletes its links only. The tag rows and the links of other ledgers stay. */
    @Test
    void deleteRemovesTheLinksButKeepsTheTagsAndOtherLinks() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 5000, "2026-11-30", "지울 것", "현금");
        long other = insertLedger(member.id(), category, "EXPENSE", 6000, "2026-11-29", "남길 것", null);
        long shared = insertTag(member.id(), "공유");
        long alone = insertTag(member.id(), "혼자");
        insertLink(ledger, shared, OLD_LINK_EPOCH);
        insertLink(ledger, alone, OLD_LINK_EPOCH);
        insertLink(other, shared, OLD_LINK_EPOCH);

        deleteLedger(member, ledger).andExpect(status().isNoContent());

        assertThat(ledgerIdsOf(member.id())).containsExactly(other);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ledger_tags WHERE ledger_id = ?", Integer.class, ledger))
                .isZero();
        assertThat(linkedTagNames(other)).containsExactly("공유");
        assertThat(tagNamesOf(member.id())).containsExactly("공유", "혼자");
    }
}
