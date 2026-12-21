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
 * Q6, R8: the tags of a result page are loaded without one query per ledger. The evidence is the number of SQL
 * statements Hibernate prepares for one search request: it is the same few statements for 1 ledger and for 30.
 */
class LedgerSearchQueryCountApiTest extends LedgerSearchTestSupport {

    /** Page of ledgers (category fetch join) + links with tags for those ids + count. */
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
