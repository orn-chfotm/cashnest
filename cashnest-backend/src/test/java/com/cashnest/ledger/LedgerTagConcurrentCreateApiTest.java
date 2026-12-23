package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/**
 * G6: 두 요청이 같은 태그를 동시에 만든다. PostgreSQL은 unique 위반 뒤에 트랜잭션을 중단하므로,
 * service는 요청 트랜잭션을 계속 쓸 수 있는 방식으로 태그를 만들어야 한다(PL 결정: 별도의
 * REQUIRES_NEW 트랜잭션으로 만든 뒤 다시 찾는다).
 *
 * 경쟁 상황은 스레드 없이 만든다: {@link LedgerSqlHook}이 service의 INSERT INTO tags가 실행되기 직전에 다른 연결에서
 * lower(name)이 같은 태그를 넣고 커밋한다. service는 조금 전에 그런 태그를 찾지 못했으므로 INSERT가
 * uk_tags_user_id_lower_name을 위반하고, 이미 있는 태그를 재사용해야 한다.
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

    /** 한 태그의 충돌이 같은 요청의 다른 새 태그를 잃게 하지 않는다. */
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

    /** 거래를 수정하는 중의 같은 경쟁 상황. */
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
