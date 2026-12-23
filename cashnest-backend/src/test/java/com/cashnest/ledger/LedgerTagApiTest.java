package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/** G1, G3, G4, G5와 L1의 태그 순서: 태그를 정규화하고, 찾거나 만들고, 교체하고, 제거하는 방식. */
class LedgerTagApiTest extends LedgerApiTestSupport {

    /** L1 순서 결정: 태그는 Java String 순서(코드 단위)로 정렬한다: Lunch, apple, 점심. */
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

    /** G1: 공백은 제거되고, 대소문자를 무시한 중복은 처음 표기만 남는다. */
    @Test
    void tagsAreTrimmedAndCaseInsensitiveDuplicatesKeepTheFirst() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        postLedger(member, Body.valid(category).with("tags", Body.tags(" 점심 ", "Lunch", "lunch", "LUNCH")).json())
                .andExpect(status().isCreated());

        assertThat(tagNamesOf(member.id())).containsExactly("Lunch", "점심");
        assertThat(linkedTagNames(ledgerIdsOf(member.id()).get(0))).containsExactly("Lunch", "점심");
    }

    /** G1: 분해된(NFD) 한글 태그는 조합된(NFC) 태그로 저장된다. */
    @Test
    void tagsAreNormalizedToNfc() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        String decomposed = "점심"; // 조합된 점심의 음절을 분해한 것

        postLedger(member, Body.valid(category).with("tags", Body.tags(decomposed)).json())
                .andExpect(status().isCreated());
        postLedger(member, Body.valid(category).with("tags", Body.tags("점심")).json())
                .andExpect(status().isCreated());

        assertThat(tagNamesOf(member.id())).containsExactly("점심");
    }

    /** G1: tags가 없거나 null이거나 비어 있으면 모두 태그 없음을 뜻한다. */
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

    /** G3: 사용자의 기존 태그는 입력한 대소문자와 관계없이 저장된 표기 그대로 재사용된다. */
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

    /** G3: 같은 태그를 한 사용자의 거래 두 개가 공유한다. */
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

    /** G3: 다른 사용자의 같은 이름 태그는 사용되지도 바뀌지도 않는다. */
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
     * G4: PUT은 태그를 교체한다. 남는 태그는 ledger_tags 행(같은 id, 같은 created_at)을 유지하고, 제거된
     * 태그는 연결만 잃고, 새 태그는 연결이 생긴다. 태그 행은 삭제되지 않는다.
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

        // "stay"는 대소문자를 달리 입력한 유지 대상 태그이고, "새태그"는 새 태그이다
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

    /** G4: 태그 없이(없거나 비어 있게) PUT하면 모든 연결이 제거되고 태그 행은 남는다. */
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

    /** G4: 같은 태그로 PUT하면 연결이 전혀 바뀌지 않는다. */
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

    /** G5: 거래를 삭제하면 그 연결만 삭제된다. 태그 행과 다른 거래의 연결은 남는다. */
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
