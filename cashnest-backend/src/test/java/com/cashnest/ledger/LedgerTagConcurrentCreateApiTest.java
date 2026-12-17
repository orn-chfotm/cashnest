package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/**
 * G6: two requests create the same tag at the same time. PostgreSQL aborts the transaction after a unique violation,
 * so the service has to create the tag in a way that leaves the request transaction usable (PL decision: a separate
 * REQUIRES_NEW transaction, then find it again).
 *
 * The race is built without threads: {@link LedgerSqlHook} inserts the same lower(name) tag on another connection and
 * commits it right before the service's INSERT INTO tags runs. The service found no such tag a moment earlier, so its
 * INSERT violates uk_tags_user_id_lower_name and it must reuse the tag that is already there.
 */
class LedgerTagConcurrentCreateApiTest extends LedgerApiTestSupport {

    private long competingTagId;

    private void armCompetingTag(long userId, String name) {
        LedgerSqlHook.arm("insert into tags", () -> competingTagId = insertTag(userId, name));
    }

    @Test
    void tagCreatedByAnotherRequestMeanwhileIsReused() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        armCompetingTag(member.id(), "lunch");

        ResultActions result = postLedger(member, Body.valid(category).with("tags", Body.tags("Lunch")).json());

        assertThat(LedgerSqlHook.fired()).as("the competing tag was committed right before the INSERT").isTrue();
        result.andExpect(status().isCreated());
        long ledger = ledgerIdsOf(member.id()).get(0);
        result.andExpect(content().json(ledgerJson(ledger, "EXPENSE", 12000, "2026-12-01", category, "식비",
                "#F97316", "UTENSILS", "점심", "카드", tagsJson(competingTagId, "lunch")), JsonCompareMode.STRICT));
        assertThat(tagNamesOf(member.id())).containsExactly("lunch");
        assertThat(linksOf(ledger)).containsOnlyKeys(competingTagId);
        assertThat(ledgerCountOf(member.id())).isEqualTo(1);
    }

    /** The conflict of one tag does not lose the other new tag of the same request. */
    @Test
    void otherNewTagsOfTheRequestAreStillCreated() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        armCompetingTag(member.id(), "lunch");

        ResultActions result = postLedger(member,
                Body.valid(category).with("tags", Body.tags("Lunch", "회사")).json());

        assertThat(LedgerSqlHook.fired()).isTrue();
        result.andExpect(status().isCreated());
        long ledger = ledgerIdsOf(member.id()).get(0);
        assertThat(tagNamesOf(member.id())).containsExactly("lunch", "회사");
        assertThat(linkedTagNames(ledger)).containsExactly("lunch", "회사");
        assertThat(linksOf(ledger)).containsOnlyKeys(competingTagId, tagIdOf(member.id(), "회사"));
    }

    /** The same race while updating a ledger. */
    @Test
    void putReusesATagCreatedByAnotherRequestMeanwhile() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 5000, "2026-11-30", "원래", "현금");
        armCompetingTag(member.id(), "lunch");

        ResultActions result = putLedger(member, ledger, Body.valid(category).with("tags", Body.tags("Lunch")).json());

        assertThat(LedgerSqlHook.fired()).isTrue();
        result.andExpect(status().isOk());
        assertThat(tagNamesOf(member.id())).containsExactly("lunch");
        assertThat(linksOf(ledger)).containsOnlyKeys(competingTagId);
    }
}
