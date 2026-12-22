package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Q5, Q7: id desc로 동순위를 가르는 정렬 순서, 페이지 경계, size 제한. */
class LedgerSearchSortPagingApiTest extends LedgerSearchTestSupport {

    /** 기본 정렬은 ledgerDate desc이고, 날짜가 같은 거래는 id desc 순이다. */
    @Test
    void defaultSortIsLedgerDateDescThenIdDesc() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long oldest = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "a", null);
        long sameDayFirst = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-03", "b", null);
        long newest = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-05", "c", null);
        long sameDaySecond = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-03", "d", null);

        assertThat(itemIds(getLedgers(member))).containsExactly(newest, sameDaySecond, sameDayFirst, oldest);
    }

    @Test
    void ledgerDateAscKeepsIdDescForTheSameDate() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long oldest = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "a", null);
        long sameDayFirst = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-03", "b", null);
        long newest = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-05", "c", null);
        long sameDaySecond = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-03", "d", null);

        assertThat(itemIds(getLedgers(member, "sort", "ledgerDate,asc")))
                .containsExactly(oldest, sameDaySecond, sameDayFirst, newest);
    }

    @Test
    void amountSortsAscAndDescWithIdDescForEqualAmounts() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long small = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "a", null);
        long bigFirst = insertLedger(member.id(), category, "EXPENSE", 900, "2026-12-01", "b", null);
        long middle = insertLedger(member.id(), category, "EXPENSE", 500, "2026-12-01", "c", null);
        long bigSecond = insertLedger(member.id(), category, "EXPENSE", 900, "2026-12-01", "d", null);

        assertThat(itemIds(getLedgers(member, "sort", "amount,asc")))
                .containsExactly(small, middle, bigSecond, bigFirst);
        assertThat(itemIds(getLedgers(member, "sort", "amount,desc")))
                .containsExactly(bigSecond, bigFirst, middle, small);
    }

    /** 정렬 파라미터가 여러 개이면 준 순서대로 적용된다. */
    @Test
    void severalSortParametersApplyInOrder() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long dec1Small = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "a", null);
        long dec1Big = insertLedger(member.id(), category, "EXPENSE", 900, "2026-12-01", "b", null);
        long dec2Small = insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-02", "c", null);
        long dec2Big = insertLedger(member.id(), category, "EXPENSE", 900, "2026-12-02", "d", null);

        assertThat(itemIds(getLedgers(member, "sort", "amount,desc", "sort", "ledgerDate,asc")))
                .containsExactly(dec1Big, dec2Big, dec1Small, dec2Small);
        assertThat(itemIds(getLedgers(member, "sort", "ledgerDate,desc", "sort", "amount,asc")))
                .containsExactly(dec2Small, dec2Big, dec1Small, dec1Big);
    }

    /** 페이지 경계: 거래 5건을 size 2로 나누면 2, 2, 1건 페이지가 되고, 끝을 넘긴 페이지는 비어 있다. */
    @Test
    void pagesSplitAtTheSizeAndReportTotals() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        List<Long> ids = new ArrayList<>();
        for (int day = 1; day <= 5; day++) {
            ids.add(insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-0" + day, "d" + day, null));
        }

        var page0 = getLedgers(member, "page", "0", "size", "2");
        page0.andExpect(status().isOk()).andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(2)).andExpect(jsonPath("$.data.totalElements").value(5))
                .andExpect(jsonPath("$.data.totalPages").value(3));
        assertThat(itemIds(page0)).containsExactly(ids.get(4), ids.get(3));
        assertThat(itemIds(getLedgers(member, "page", "1", "size", "2"))).containsExactly(ids.get(2), ids.get(1));
        var page2 = getLedgers(member, "page", "2", "size", "2");
        page2.andExpect(jsonPath("$.data.page").value(2)).andExpect(jsonPath("$.data.totalElements").value(5));
        assertThat(itemIds(page2)).containsExactly(ids.get(0));
        var page3 = getLedgers(member, "page", "3", "size", "2");
        page3.andExpect(status().isOk()).andExpect(jsonPath("$.data.page").value(3))
                .andExpect(jsonPath("$.data.totalElements").value(5)).andExpect(jsonPath("$.data.totalPages").value(3));
        assertThat(itemIds(page3)).isEmpty();
    }

    @Test
    void exactMultipleOfTheSizeHasNoExtraPage() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        for (int day = 1; day <= 4; day++) {
            insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-0" + day, "d" + day, null);
        }

        getLedgers(member, "size", "2").andExpect(jsonPath("$.data.totalElements").value(4))
                .andExpect(jsonPath("$.data.totalPages").value(2));
    }

    /** 기본 size는 20이고, 100을 넘는 size는 100으로 처리된다. */
    @Test
    void defaultSizeIs20AndSizeAbove100IsHandledAs100() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        for (int i = 0; i < 25; i++) {
            insertLedger(member.id(), category, "EXPENSE", 100, "2026-12-01", "m" + i, null);
        }

        var byDefault = getLedgers(member);
        byDefault.andExpect(jsonPath("$.data.size").value(20)).andExpect(jsonPath("$.data.totalElements").value(25))
                .andExpect(jsonPath("$.data.totalPages").value(2));
        assertThat(itemIds(byDefault)).hasSize(20);
        getLedgers(member, "size", "101").andExpect(status().isOk()).andExpect(jsonPath("$.data.size").value(100))
                .andExpect(jsonPath("$.data.totalPages").value(1));
        assertThat(itemIds(getLedgers(member, "size", "101"))).hasSize(25);
    }
}
