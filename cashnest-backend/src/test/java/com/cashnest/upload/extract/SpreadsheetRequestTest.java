package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.SheetRow;
import com.cashnest.upload.file.SpreadsheetContent;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 다른 양식의 열 뜻을 물을 때 AI에 보내는 것. 모든 값은 가상이다. */
class SpreadsheetRequestTest extends ExtractorTestSupport {

    private static final String SYLLABLES = "가나다라마바사아자차카타파하거너더러머버";

    @Test
    void sendsAtMostFifteenRowsWithRowNumbersAndColumnLetters() {
        List<SheetRow> rows = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            // 빈 행을 뺀 파일 행 번호라 건너뛰는 번호가 있다
            rows.add(sheetRow(i * 2 + 1, "표" + SYLLABLES.charAt(i), "값"));
        }

        extract(new SpreadsheetContent(rows));

        assertThat(ai.requests).hasSize(1);
        AiRequest<?> request = ai.requests.get(0);
        assertThat(request.feature()).isEqualTo(AiFeature.UPLOAD_SCAN);
        assertThat(request.resultType()).isEqualTo(ColumnsAnswer.class);
        assertThat(request.images()).isEmpty();
        assertThat(request.systemPrompt()).containsPattern("[가-힣]").contains("지시");
        JsonNode body = body(request);
        assertThat(body.propertyNames()).containsExactly("rows");
        assertThat(body.get("rows").size()).isEqualTo(15);
        for (int i = 0; i < 15; i++) {
            JsonNode row = body.get("rows").get(i);
            assertThat(row.propertyNames()).containsExactlyInAnyOrder("row", "cells");
            assertThat(row.get("row").asInt()).isEqualTo(i * 2 + 1);
            assertThat(strings(row.get("cells"))).containsExactly("A=표" + SYLLABLES.charAt(i), "B=값");
        }
    }

    @Test
    void replacesEveryDigitWithNine() {
        ai.columns(new ColumnsAnswer(2, "A", "B", null, "C", null, "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "2026년 12월 명세서 계좌 110-234-567890"),
                sheetRow(2, "이용일", "이용금액", "가맹점명", "카드번호"),
                sheetRow(3, "2026-12-01", "12,000", "2마트 ３호점", "1234-5678-9012-3456"),
                sheetRow(4, "2026-12-02", "５００", "달빛카페", "１２３４"),
                sheetRow(5, "2026-12-03", "300", "별빛서점", "")));

        assertThat(ai.requests).isNotEmpty();
        JsonNode body = body(ai.requests.get(0));
        assertThat(allStrings(body)).isNotEmpty().noneMatch(value -> value.matches("(?s).*[0-8０-９].*"));
        assertThat(numericProperties(body)).containsOnly("row");
        assertThat(strings(body.get("rows").get(2).get("cells"))).contains("A=9999-99-99", "B=99,999",
                "C=9마트 9호점", "D=9999-9999-9999-9999");
        // 가린 것은 요청뿐이고 후보는 원래 값이다
        assertThat(row(result, 3).amount()).isEqualTo(12000L);
        assertThat(row(result, 3).memo()).isEqualTo("2마트 ３호점");
    }

    @Test
    void hidesValuesNextToWordsMeaningAName() {
        extract(sheet(
                sheetRow(1, "성명: 홍가상"),
                sheetRow(2, "고객명 김가상 님"),
                sheetRow(3, "예금주", "이가상"),
                sheetRow(4, "카드 소유자", "박가상"),
                sheetRow(5, "이름 : 최가상")));

        assertThat(ai.requests).hasSize(1);
        AiRequest<?> request = ai.requests.get(0);
        assertThat(request.systemPrompt() + request.userText())
                .doesNotContain("홍가상", "김가상", "이가상", "박가상", "최가상");
    }

    @Test
    void hidesEveryValueUnderANameHeaderAndKeepsTheOtherColumns() {
        extract(sheet(
                sheetRow(1, "이용일", "이용금액", "가맹점명", "이름"),
                sheetRow(2, "2026-12-01", "1000", "행복식당", "정가상"),
                sheetRow(3, "2026-12-02", "2000", "달빛카페", "강가상")));

        assertThat(ai.requests).hasSize(1);
        AiRequest<?> request = ai.requests.get(0);
        assertThat(request.systemPrompt() + request.userText())
                .doesNotContain("정가상", "강가상")
                .contains("A=이용일", "B=이용금액", "C=가맹점명", "C=행복식당", "C=달빛카페");
    }

    @Test
    void sendsNoMemberIdentifiersOrCategoryIds() {
        long categoryId = addCategoryWithRecognizableId(userId, EXPENSE, "내전용지출");

        extract(sheet(sheetRow(1, "날짜", "금액"), sheetRow(2, "2026-12-01", "100")));

        assertThat(ai.requests).hasSize(1);
        AiRequest<?> request = ai.requests.get(0);
        // 카테고리 id의 숫자를 가렸을 때의 모양까지 없어야 한다
        assertThat(request.systemPrompt() + request.userText()).doesNotContain(email, String.valueOf(categoryId),
                "9".repeat(10), "내전용지출", ".xlsx", ".csv");
        assertThat(numericProperties(body(request))).containsOnly("row");
    }
}
