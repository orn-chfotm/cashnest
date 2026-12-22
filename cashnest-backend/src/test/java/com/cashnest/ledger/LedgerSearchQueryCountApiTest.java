package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Q6, R8: 결과 페이지의 태그는 거래마다 쿼리를 날리지 않고 불러온다. 근거는 검색 요청 하나에 Hibernate가
 * 준비하는 SQL 문 개수이며, 거래가 1건이든 30건이든 같은 몇 개의 문장이다.
 */
class LedgerSearchQueryCountApiTest extends LedgerSearchTestSupport {

    /** 거래 페이지(카테고리 fetch join) + 그 id들의 태그가 달린 연결 + count. */
    private static final long MAX_STATEMENTS = 3;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @AfterEach
    void stopStatistics() {
        entityManagerFactory.unwrap(SessionFactory.class).getStatistics().setStatisticsEnabled(false);
    }

    @Test
    void statementCountDoesNotGrowWithTheNumberOfLedgersOrTags() throws Exception {
        long statementsForOne = statementsOfSearchWithLedgers(1);
        long statementsForThirty = statementsOfSearchWithLedgers(30);

        assertThat(statementsForOne).isLessThanOrEqualTo(MAX_STATEMENTS);
        assertThat(statementsForThirty).isEqualTo(statementsForOne);
    }

    private long statementsOfSearchWithLedgers(int ledgerCount) throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long lunch = insertTag(member.id(), "점심");
        long work = insertTag(member.id(), "회사");
        for (int i = 0; i < ledgerCount; i++) {
            long ledger = insertLedger(member.id(), category, "EXPENSE", 100 + i, "2026-12-01", "m" + i, null);
            insertLink(ledger, lunch, OLD_LINK_EPOCH);
            insertLink(ledger, work, OLD_LINK_EPOCH);
        }
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        getLedgers(member, "size", "100").andExpect(status().isOk());

        long count = statistics.getPrepareStatementCount();
        statistics.setStatisticsEnabled(false);
        return count;
    }
}
