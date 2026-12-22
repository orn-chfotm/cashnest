package com.cashnest.ledger;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.json.JsonCompareMode;

/** Q3 keyword 길이, Q4 날짜 범위와 형식 오류, Q5 정렬 허용 목록: 400 INVALID_INPUT 본문. */
class LedgerSearchValidationApiTest extends LedgerSearchTestSupport {

    private static final String FORMAT_REASON = "형식이 올바르지 않습니다.";

    @Test
    void keywordOf50CharactersIsAcceptedAnd51IsRejected() throws Exception {
        Member member = newMember();

        getLedgers(member, "keyword", "가".repeat(50)).andExpect(status().isOk());
        getLedgers(member, "keyword", "가".repeat(51)).andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("keyword", "검색어는 50자 이하로 입력해주세요."),
                        JsonCompareMode.STRICT));
    }

    @Test
    void fromAfterToIsRejectedWithTheDateRangeField() throws Exception {
        Member member = newMember();

        getLedgers(member, "from", "2026-12-02", "to", "2026-12-01").andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("dateRangeValid", "시작일은 종료일보다 늦을 수 없습니다."),
                        JsonCompareMode.STRICT));
        getLedgers(member, "from", "2026-12-01", "to", "2026-12-01").andExpect(status().isOk());
    }

    @Test
    void dateFormatErrorsNameTheParameter() throws Exception {
        Member member = newMember();

        for (String bad : new String[] {"2026-13-01", "2026-02-30", "20261201", "abc", "2026-1-1"}) {
            getLedgers(member, "from", bad).andExpect(status().isBadRequest())
                    .andExpect(content().json(invalidInputBody("from", FORMAT_REASON), JsonCompareMode.STRICT));
            getLedgers(member, "to", bad).andExpect(status().isBadRequest())
                    .andExpect(content().json(invalidInputBody("to", FORMAT_REASON), JsonCompareMode.STRICT));
        }
    }

    /** PL 결정: 2000-01-01..2099-12-31 밖의 날짜는 그 파라미터의 형식 오류이다. */
    @Test
    void datesOutsideTheSupportedRangeAreRejectedAndTheBoundsAreAccepted() throws Exception {
        Member member = newMember();

        getLedgers(member, "from", "1999-12-31").andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("from", FORMAT_REASON), JsonCompareMode.STRICT));
        getLedgers(member, "to", "2100-01-01").andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("to", FORMAT_REASON), JsonCompareMode.STRICT));
        getLedgers(member, "to", "1999-12-31").andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("to", FORMAT_REASON), JsonCompareMode.STRICT));
        getLedgers(member, "from", "2100-01-01").andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("from", FORMAT_REASON), JsonCompareMode.STRICT));
        getLedgers(member, "from", "2000-01-01", "to", "2099-12-31").andExpect(status().isOk());
    }

    @Test
    void typeAndNumberFormatErrorsNameTheParameter() throws Exception {
        Member member = newMember();

        getLedgers(member, "type", "SAVING").andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("type", FORMAT_REASON), JsonCompareMode.STRICT));
        getLedgers(member, "categoryId", "abc").andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("categoryId", FORMAT_REASON), JsonCompareMode.STRICT));
        getLedgers(member, "tagId", "abc").andExpect(status().isBadRequest())
                .andExpect(content().json(invalidInputBody("tagId", FORMAT_REASON), JsonCompareMode.STRICT));
    }

    /** Q5: ledgerDate와 amount 밖의 필드는 400 INVALID_INPUT이다. */
    @Test
    void sortOutsideTheWhitelistIsRejected() throws Exception {
        Member member = newMember();

        for (String sort : new String[] {"memo,asc", "id,asc", "paymentMethod,desc"}) {
            getLedgers(member, "sort", sort).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
        }
        getLedgers(member, "sort", "amount,asc", "sort", "memo,desc").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"));
    }
}
