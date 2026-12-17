package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

/** L9: 401 without the access token, 403 without the CSRF pair (security filter chain applied). */
class LedgerAccessApiTest extends LedgerApiTestSupport {

    @Test
    void withoutAccessTokenEveryLedgerApiIsUnauthorized() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 5000, "2026-11-30", "원래", "현금");
        String body = Body.valid(category).json();

        send(post("/api/ledgers"), null, true, body)
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
        send(get("/api/ledgers/" + ledger), null, false, null)
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
        send(put("/api/ledgers/" + ledger), null, true, body)
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));
        send(delete("/api/ledgers/" + ledger), null, true, null)
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|5000|2026-11-30|원래|현금|" + category);
    }

    @Test
    void withoutCsrfPostPutAndDeleteAreForbidden() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");
        long ledger = insertLedger(member.id(), category, "EXPENSE", 5000, "2026-11-30", "원래", "현금");
        String body = Body.valid(category).json();

        send(post("/api/ledgers"), member, false, body)
                .andExpect(status().isForbidden())
                .andExpect(content().json(FORBIDDEN_BODY, JsonCompareMode.STRICT));
        send(put("/api/ledgers/" + ledger), member, false, body)
                .andExpect(status().isForbidden())
                .andExpect(content().json(FORBIDDEN_BODY, JsonCompareMode.STRICT));
        send(delete("/api/ledgers/" + ledger), member, false, null)
                .andExpect(status().isForbidden())
                .andExpect(content().json(FORBIDDEN_BODY, JsonCompareMode.STRICT));

        assertThat(ledgerRowsOf(member.id())).containsExactly("EXPENSE|5000|2026-11-30|원래|현금|" + category);
        assertThat(tagCountOf(member.id())).isZero();
    }
}
