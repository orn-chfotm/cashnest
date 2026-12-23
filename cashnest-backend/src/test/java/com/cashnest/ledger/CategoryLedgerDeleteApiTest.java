package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 데이터 모델 4절 삭제 필수 테스트 (1)(action 있음), (3)(삭제 부분), (4)~(9)와 예전 probe 테이블 테스트의
 * 실제 ledgers 테이블 버전(K9). fixture는 JDBC 행이고 테스트마다 자기 사용자를 가진다.
 * 경쟁 상황은 {@link LedgerSqlHook}으로 흉내 낸다. 다른 연결이 문장 실행 직전에 변경을 커밋한다.
 */
class CategoryLedgerDeleteApiTest extends LedgerApiTestSupport {

    private static final String MOVE_TARGET_NOT_FOUND_BODY = """
            {"code":"CATEGORY_MOVE_TARGET_NOT_FOUND","message":"거래를 옮길 카테고리를 찾을 수 없습니다.","details":[]}""";
    private static final String MOVE_TARGET_INVALID_BODY = """
            {"code":"CATEGORY_MOVE_TARGET_INVALID","message":"거래는 같은 유형의 다른 카테고리로만 옮길 수 있습니다.","details":[]}""";
    private static final String INVALID_FORMAT = "형식이 올바르지 않습니다.";
    private static final String TARGET_REQUIRED = "거래를 옮길 카테고리를 선택해주세요.";
    private static final String TARGET_ONLY_FOR_MOVE = "거래를 옮길 때만 대상 카테고리를 지정할 수 있습니다.";

    private ResultActions deleteWith(Member member, long id, String query) throws Exception {
        return send(delete("/api/categories/" + id + query), member, true, null);
    }

    private int categoryCountOf(long categoryId) {
        return jdbc.queryForObject("SELECT count(*) FROM categories WHERE id = ?", Integer.class, categoryId);
    }

    private void makeAllLedgersOld(long... userIds) {
        for (long userId : userIds) {
            jdbc.update("UPDATE ledgers SET updated_at = to_timestamp(?) WHERE user_id = ?", OLD_LINK_EPOCH, userId);
        }
    }

    /** updated_at이 fixture 값보다 새로운 사용자 거래의 id 목록. */
    private List<Long> touchedLedgerIds(long userId) {
        return jdbc.queryForList("SELECT id FROM ledgers WHERE user_id = ? AND updated_at > to_timestamp(?) ORDER BY id",
                Long.class, userId, OLD_LINK_EPOCH);
    }

    /** MOVE·DELETE 테스트가 쓰는 두 사용자의 fixture. */
    private final class World {

        final Member member;
        final Member other;
        final long source;
        final long target;
        final long bystander;
        final long otherSource;
        final long sourceLedger1;
        final long sourceLedger2;
        final long bystanderLedger;
        final long otherLedger;
        final long sharedTag;
        final long soloTag;

        World() throws Exception {
            member = newMember();
            other = newMember();
            source = idOf(member.id(), "EXPENSE", "식비");
            target = idOf(member.id(), "EXPENSE", "교통");
            bystander = idOf(member.id(), "EXPENSE", "쇼핑");
            otherSource = idOf(other.id(), "EXPENSE", "식비");
            sourceLedger1 = insertLedger(member.id(), source, "EXPENSE", 1000, "2026-12-01", "하나", "카드");
            sourceLedger2 = insertLedger(member.id(), source, "EXPENSE", 2000, "2026-12-02", null, null);
            bystanderLedger = insertLedger(member.id(), bystander, "EXPENSE", 3000, "2026-12-03", "셋", "현금");
            otherLedger = insertLedger(other.id(), otherSource, "EXPENSE", 4000, "2026-12-04", "넷", null);
            sharedTag = insertTag(member.id(), "점심");
            soloTag = insertTag(member.id(), "회사");
            insertLink(sourceLedger1, sharedTag, OLD_LINK_EPOCH);
            insertLink(sourceLedger1, soloTag, OLD_LINK_EPOCH);
            insertLink(sourceLedger2, sharedTag, OLD_LINK_EPOCH);
            insertLink(bystanderLedger, sharedTag, OLD_LINK_EPOCH);
            insertLink(otherLedger, insertTag(other.id(), "타인"), OLD_LINK_EPOCH);
            makeAllLedgersOld(member.id(), other.id());
        }

        List<String> originalMemberRows() {
            return List.of(
                    "EXPENSE|1000|2026-12-01|하나|카드|" + source,
                    "EXPENSE|2000|2026-12-02|<null>|<null>|" + source,
                    "EXPENSE|3000|2026-12-03|셋|현금|" + bystander);
        }

        List<String> otherMemberRows() {
            return List.of("EXPENSE|4000|2026-12-04|넷|<null>|" + otherSource);
        }
    }

    // ---- (4) action 없음

    /** (4): 거래가 카테고리를 쓰는데 action이 없으면 409이고 아무것도 바뀌지 않는다. */
    @Test
    void categoryUsedByLedgersIsNotDeletedWithoutAnAction() throws Exception {
        World w = new World();

        deleteWith(w.member, w.source, "").andExpect(status().isConflict())
                .andExpect(content().json(CATEGORY_IN_USE_BODY, JsonCompareMode.STRICT));

        assertThat(categoryCountOf(w.source)).isEqualTo(1);
        assertThat(ledgerRowsOf(w.member.id())).containsExactlyElementsOf(w.originalMemberRows());
        assertThat(linkCountOf(w.sourceLedger1)).isEqualTo(2);
        assertThat(touchedLedgerIds(w.member.id())).isEmpty();
    }

    /** (2)/(4): 다른 카테고리가 쓰이고 있어도, 거래가 쓰지 않는 사용자의 카테고리는 삭제된다. */
    @Test
    void unusedCategoryIsDeletedWhileOtherCategoriesHaveLedgers() throws Exception {
        World w = new World();
        long free = idOf(w.member.id(), "EXPENSE", "교육");

        deleteWith(w.member, free, "").andExpect(status().isNoContent()).andExpect(content().string(""));

        assertThat(categoryCountOf(free)).isZero();
        assertThat(idsOf(w.member.id(), "EXPENSE")).hasSize(11).contains(w.source, w.target, w.bystander);
        assertThat(ledgerRowsOf(w.member.id())).containsExactlyElementsOf(w.originalMemberRows());
    }

    /** 거래가 없으면 action은 상관없고 카테고리만 삭제된다. */
    @Test
    void anActionIsHarmlessWhenNoLedgerUsesTheCategory() throws Exception {
        Member member = newMember();
        long moveSource = idOf(member.id(), "EXPENSE", "식비");
        long deleteSource = idOf(member.id(), "EXPENSE", "카페·간식");
        long target = idOf(member.id(), "EXPENSE", "교통");

        deleteWith(member, moveSource, "?ledgerAction=MOVE&targetCategoryId=" + target)
                .andExpect(status().isNoContent());
        deleteWith(member, deleteSource, "?ledgerAction=DELETE").andExpect(status().isNoContent());

        assertThat(idsOf(member.id(), "EXPENSE")).hasSize(10).contains(target)
                .doesNotContain(moveSource, deleteSource);
    }

    // ---- (5) MOVE

    @Test
    void moveMovesEveryLedgerOfTheCategoryAndDeletesIt() throws Exception {
        World w = new World();
        Map<Long, String> linksBefore1 = linksOf(w.sourceLedger1);
        Map<Long, String> linksBefore2 = linksOf(w.sourceLedger2);
        Map<Long, String> bystanderLinks = linksOf(w.bystanderLedger);

        deleteWith(w.member, w.source, "?ledgerAction=MOVE&targetCategoryId=" + w.target)
                .andExpect(status().isNoContent()).andExpect(content().string(""));

        assertThat(categoryCountOf(w.source)).isZero();
        assertThat(ledgerRowsOf(w.member.id())).containsExactly(
                "EXPENSE|1000|2026-12-01|하나|카드|" + w.target,
                "EXPENSE|2000|2026-12-02|<null>|<null>|" + w.target,
                "EXPENSE|3000|2026-12-03|셋|현금|" + w.bystander);
        assertThat(ledgerRowsOf(w.other.id())).containsExactlyElementsOf(w.otherMemberRows());
        // 옮긴 거래의 updated_at만 바뀐다
        assertThat(touchedLedgerIds(w.member.id())).containsExactly(w.sourceLedger1, w.sourceLedger2);
        assertThat(touchedLedgerIds(w.other.id())).isEmpty();
        // 태그 연결은 그대로 유지된다
        assertThat(linksOf(w.sourceLedger1)).isEqualTo(linksBefore1);
        assertThat(linksOf(w.sourceLedger2)).isEqualTo(linksBefore2);
        assertThat(linksOf(w.bystanderLedger)).isEqualTo(bystanderLinks);
        assertThat(linkedTagNames(w.sourceLedger1)).containsExactly("점심", "회사");
        assertThat(tagCountOf(w.member.id())).isEqualTo(2);
    }

    // ---- (6) DELETE

    @Test
    void deleteRemovesTheLedgersAndTheirLinksButKeepsTheTags() throws Exception {
        World w = new World();
        Map<Long, String> bystanderLinks = linksOf(w.bystanderLedger);

        deleteWith(w.member, w.source, "?ledgerAction=DELETE").andExpect(status().isNoContent())
                .andExpect(content().string(""));

        assertThat(categoryCountOf(w.source)).isZero();
        assertThat(ledgerRowsOf(w.member.id())).containsExactly("EXPENSE|3000|2026-12-03|셋|현금|" + w.bystander);
        assertThat(ledgerRowsOf(w.other.id())).containsExactlyElementsOf(w.otherMemberRows());
        assertThat(linkCountOf(w.sourceLedger1)).isZero();
        assertThat(linkCountOf(w.sourceLedger2)).isZero();
        assertThat(linksOf(w.bystanderLedger)).isEqualTo(bystanderLinks);
        assertThat(linkCountOf(w.otherLedger)).isEqualTo(1);
        assertThat(tagNamesOf(w.member.id())).containsExactly("점심", "회사");
        assertThat(tagCountOf(w.other.id())).isEqualTo(1);
        assertThat(touchedLedgerIds(w.member.id())).isEmpty();
    }

    // ---- (1) 유형의 마지막 카테고리, action 있음

    @Test
    void lastCategoryOfTheTypeIsKeptEvenWithAnActionAndItsLedgersStay() throws Exception {
        Member member = newMember();
        keepOnly(member.id(), "INCOME", 1);
        long onlyIncome = idsOf(member.id(), "INCOME").get(0);
        long expense = idOf(member.id(), "EXPENSE", "식비");
        insertLedger(member.id(), onlyIncome, "INCOME", 9000, "2026-12-01", "월급", null);

        deleteWith(member, onlyIncome, "?ledgerAction=DELETE").andExpect(status().isConflict())
                .andExpect(content().json(CATEGORY_LAST_IN_TYPE_BODY, JsonCompareMode.STRICT));
        // 이 검사가 대상 검사보다 먼저이므로 지출 유형 대상이어도 LAST_IN_TYPE이 나온다
        deleteWith(member, onlyIncome, "?ledgerAction=MOVE&targetCategoryId=" + expense)
                .andExpect(status().isConflict())
                .andExpect(content().json(CATEGORY_LAST_IN_TYPE_BODY, JsonCompareMode.STRICT));

        assertThat(idsOf(member.id(), "INCOME")).containsExactly(onlyIncome);
        assertThat(ledgerRowsOf(member.id())).containsExactly("INCOME|9000|2026-12-01|월급|<null>|" + onlyIncome);
    }

    // ---- (3) 소유권

    @Test
    void anotherMembersCategoryIsNotFoundWithAnActionAndNothingChanges() throws Exception {
        World w = new World();

        deleteWith(w.member, w.otherSource, "?ledgerAction=MOVE&targetCategoryId=" + w.target)
                .andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));
        deleteWith(w.member, w.otherSource, "?ledgerAction=DELETE").andExpect(status().isNotFound())
                .andExpect(content().json(CATEGORY_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(categoryCountOf(w.otherSource)).isEqualTo(1);
        assertThat(ledgerRowsOf(w.other.id())).containsExactlyElementsOf(w.otherMemberRows());
        assertThat(ledgerRowsOf(w.member.id())).containsExactlyElementsOf(w.originalMemberRows());
    }

    // ---- (7) MOVE 대상 검사

    @Test
    void missingOrAnotherMembersTargetIsNotFound() throws Exception {
        World w = new World();
        long otherTarget = idOf(w.other.id(), "EXPENSE", "교통");

        deleteWith(w.member, w.source, "?ledgerAction=MOVE&targetCategoryId=999999999")
                .andExpect(status().isNotFound())
                .andExpect(content().json(MOVE_TARGET_NOT_FOUND_BODY, JsonCompareMode.STRICT));
        deleteWith(w.member, w.source, "?ledgerAction=MOVE&targetCategoryId=" + otherTarget)
                .andExpect(status().isNotFound())
                .andExpect(content().json(MOVE_TARGET_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(categoryCountOf(w.source)).isEqualTo(1);
        assertThat(ledgerRowsOf(w.member.id())).containsExactlyElementsOf(w.originalMemberRows());
        assertThat(ledgerRowsOf(w.other.id())).containsExactlyElementsOf(w.otherMemberRows());
        assertThat(touchedLedgerIds(w.member.id())).isEmpty();
    }

    @Test
    void targetOfAnotherTypeOrTheCategoryItselfIsInvalid() throws Exception {
        World w = new World();
        long incomeTarget = idOf(w.member.id(), "INCOME", "월급");

        deleteWith(w.member, w.source, "?ledgerAction=MOVE&targetCategoryId=" + incomeTarget)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(MOVE_TARGET_INVALID_BODY, JsonCompareMode.STRICT));
        deleteWith(w.member, w.source, "?ledgerAction=MOVE&targetCategoryId=" + w.source)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(MOVE_TARGET_INVALID_BODY, JsonCompareMode.STRICT));

        assertThat(categoryCountOf(w.source)).isEqualTo(1);
        assertThat(ledgerRowsOf(w.member.id())).containsExactlyElementsOf(w.originalMemberRows());
        assertThat(touchedLedgerIds(w.member.id())).isEmpty();
    }

    // ---- (8) 쿼리 값

    @Test
    void unknownLedgerActionIsInvalidInputOnLedgerAction() throws Exception {
        World w = new World();

        deleteWith(w.member, w.source, "?ledgerAction=ARCHIVE").andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("ledgerAction", INVALID_FORMAT), JsonCompareMode.STRICT));

        assertThat(categoryCountOf(w.source)).isEqualTo(1);
        assertThat(ledgerRowsOf(w.member.id())).containsExactlyElementsOf(w.originalMemberRows());
    }

    @Test
    void moveWithoutATargetIsInvalidInput() throws Exception {
        World w = new World();

        deleteWith(w.member, w.source, "?ledgerAction=MOVE").andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("targetCategoryId", TARGET_REQUIRED),
                        JsonCompareMode.STRICT));

        assertThat(categoryCountOf(w.source)).isEqualTo(1);
        assertThat(ledgerRowsOf(w.member.id())).containsExactlyElementsOf(w.originalMemberRows());
    }

    @Test
    void aTargetWithoutMoveIsInvalidInput() throws Exception {
        World w = new World();
        String onlyForMove = invalidInputBody("targetCategoryId", TARGET_ONLY_FOR_MOVE);

        deleteWith(w.member, w.source, "?ledgerAction=DELETE&targetCategoryId=" + w.target)
                .andExpect(status().isBadRequest()).andExpect(content().json(onlyForMove, JsonCompareMode.STRICT));
        deleteWith(w.member, w.source, "?targetCategoryId=" + w.target).andExpect(status().isBadRequest())
                .andExpect(content().json(onlyForMove, JsonCompareMode.STRICT));

        assertThat(categoryCountOf(w.source)).isEqualTo(1);
        assertThat(ledgerRowsOf(w.member.id())).containsExactlyElementsOf(w.originalMemberRows());
    }

    /** K3: 쿼리 값 검사가 소유권 검사보다 먼저이다. */
    @Test
    void queryValueErrorComesBeforeTheOwnershipCheck() throws Exception {
        Member member = newMember();

        deleteWith(member, 999_999_999L, "?ledgerAction=ARCHIVE").andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("ledgerAction", INVALID_FORMAT), JsonCompareMode.STRICT));
    }

    // ---- (9) 원자성(K7)

    /**
     * (9) MOVE: 카테고리 DELETE 문 직전에 다른 연결이 그 카테고리를 쓰는 거래를 커밋한다.
     * flush가 fk_ledgers_category를 위반한다: 409 CATEGORY_IN_USE이고 옮긴 거래는 원래대로 돌아간다.
     */
    @Test
    void moveIsRolledBackWhenTheCategoryDeleteViolatesTheForeignKey() throws Exception {
        World w = new World();
        LedgerSqlHook.arm("delete from categories",
                () -> insertLedger(w.member.id(), w.source, "EXPENSE", 5000, "2026-12-05", "경합", null));

        deleteWith(w.member, w.source, "?ledgerAction=MOVE&targetCategoryId=" + w.target)
                .andExpect(status().isConflict())
                .andExpect(content().json(CATEGORY_IN_USE_BODY, JsonCompareMode.STRICT));

        assertThat(LedgerSqlHook.fired()).isTrue();
        assertThat(categoryCountOf(w.source)).isEqualTo(1);
        assertThat(ledgerRowsOf(w.member.id())).containsExactly(
                "EXPENSE|1000|2026-12-01|하나|카드|" + w.source,
                "EXPENSE|2000|2026-12-02|<null>|<null>|" + w.source,
                "EXPENSE|3000|2026-12-03|셋|현금|" + w.bystander,
                "EXPENSE|5000|2026-12-05|경합|<null>|" + w.source);
        assertThat(touchedLedgerIds(w.member.id())).doesNotContain(w.sourceLedger1, w.sourceLedger2);
        assertThat(linkCountOf(w.sourceLedger1)).isEqualTo(2);
    }

    /** (9) DELETE: 같은 경쟁 상황이며, 삭제한 거래와 그 연결이 되살아난다. */
    @Test
    void deleteIsRolledBackWhenTheCategoryDeleteViolatesTheForeignKey() throws Exception {
        World w = new World();
        LedgerSqlHook.arm("delete from categories",
                () -> insertLedger(w.member.id(), w.source, "EXPENSE", 5000, "2026-12-05", "경합", null));

        deleteWith(w.member, w.source, "?ledgerAction=DELETE").andExpect(status().isConflict())
                .andExpect(content().json(CATEGORY_IN_USE_BODY, JsonCompareMode.STRICT));

        assertThat(LedgerSqlHook.fired()).isTrue();
        assertThat(categoryCountOf(w.source)).isEqualTo(1);
        assertThat(ledgerRowsOf(w.member.id())).containsExactly(
                "EXPENSE|1000|2026-12-01|하나|카드|" + w.source,
                "EXPENSE|2000|2026-12-02|<null>|<null>|" + w.source,
                "EXPENSE|3000|2026-12-03|셋|현금|" + w.bystander,
                "EXPENSE|5000|2026-12-05|경합|<null>|" + w.source);
        assertThat(linkCountOf(w.sourceLedger1)).isEqualTo(2);
        assertThat(linkCountOf(w.sourceLedger2)).isEqualTo(1);
        assertThat(tagNamesOf(w.member.id())).containsExactly("점심", "회사");
    }

    /**
     * K7, 처리 중 MOVE 대상이 삭제됨: 일괄 UPDATE가 fk_ledgers_category를 위반하고 service는
     * 404 CATEGORY_MOVE_TARGET_NOT_FOUND로 응답한다(위와 같은 제약 이름이며 단계로 구분한다).
     */
    @Test
    void moveTargetDeletedMeanwhileIsMoveTargetNotFound() throws Exception {
        World w = new World();
        LedgerSqlHook.arm("update ledgers", () -> jdbc.update("DELETE FROM categories WHERE id = ?", w.target));

        deleteWith(w.member, w.source, "?ledgerAction=MOVE&targetCategoryId=" + w.target)
                .andExpect(status().isNotFound())
                .andExpect(content().json(MOVE_TARGET_NOT_FOUND_BODY, JsonCompareMode.STRICT));

        assertThat(LedgerSqlHook.fired()).isTrue();
        assertThat(categoryCountOf(w.target)).isZero();
        assertThat(categoryCountOf(w.source)).isEqualTo(1);
        assertThat(ledgerRowsOf(w.member.id())).containsExactlyElementsOf(w.originalMemberRows());
        assertThat(touchedLedgerIds(w.member.id())).isEmpty();
    }

    // ---- K9: 예전 probe 테이블 테스트, 이제 실제 ledgers 테이블(복합 FK) 기준

    /**
     * 실제 테이블에서의 X4: service가 검사할 때는 카테고리를 쓰는 곳이 없고, DELETE 문 직전에 다른 연결이
     * 그 카테고리의 거래를 커밋한다. flush가 fk_ledgers_category를 위반한다: 409 CATEGORY_IN_USE.
     */
    @Test
    void ledgerSavedMeanwhileMakesTheDeleteFlushAnInUseConflict() throws Exception {
        Member member = newMember();
        long referenced = idOf(member.id(), "EXPENSE", "식비");
        LedgerSqlHook.arm("delete from categories",
                () -> insertLedger(member.id(), referenced, "EXPENSE", 5000, "2026-12-05", "경합", null));

        deleteCategory(member, referenced).andExpect(status().isConflict())
                .andExpect(content().json(CATEGORY_IN_USE_BODY, JsonCompareMode.STRICT));

        assertThat(LedgerSqlHook.fired()).isTrue();
        assertThat(rowsOf(member.id())).containsExactlyElementsOf(DEFAULT_ROWS);
        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|5000|2026-12-05|경합|<null>|" + referenced);
    }

    /** 실제 테이블에서의 X4: 사용자의 다른 카테고리에 거래가 있어도, 아무도 참조하지 않는 카테고리는 삭제된다. */
    @Test
    void unreferencedCategoryIsDeletedWhileAnotherCategoryHasLedgers() throws Exception {
        Member member = newMember();
        long referenced = idOf(member.id(), "EXPENSE", "식비");
        long free = idOf(member.id(), "EXPENSE", "교통");
        insertLedger(member.id(), referenced, "EXPENSE", 5000, "2026-12-05", "남음", null);

        deleteCategory(member, free).andExpect(status().isNoContent());

        assertThat(idsOf(member.id(), "EXPENSE")).hasSize(11).contains(referenced).doesNotContain(free);
        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|5000|2026-12-05|남음|<null>|" + referenced);
    }
}
