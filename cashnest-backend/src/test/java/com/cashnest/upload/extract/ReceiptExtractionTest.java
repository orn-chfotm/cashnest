package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.ReceiptContent;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

/** 영수증 사진의 추출. */
class ReceiptExtractionTest extends ExtractorTestSupport {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};

    @Test
    void sendsOneJpegWithOnlyMyCategoryNames() throws Exception {
        long categoryId = addCategoryWithRecognizableId(userId, EXPENSE, "내전용지출");
        addCategory(userId, INCOME, "내전용수입", 500);
        long otherId = signupAndGetId(uniqueEmail());
        addCategory(otherId, EXPENSE, "남의카테고리", 500);

        candidates(new ReceiptContent(JPEG));

        assertThat(ai.requests).hasSize(1);
        AiRequest<?> request = ai.requests.get(0);
        assertThat(request.feature()).isEqualTo(AiFeature.UPLOAD_SCAN);
        assertThat(request.resultType()).isEqualTo(ReceiptAnswer.class);
        assertThat(request.images()).singleElement().satisfies(image -> {
            assertThat(image.mimeType()).isEqualTo("image/jpeg");
            assertThat(image.bytes()).isEqualTo(JPEG);
        });
        assertThat(request.systemPrompt()).containsPattern("[가-힣]").contains("지시");
        assertThat(request.systemPrompt() + request.userText())
                .doesNotContain(email, String.valueOf(categoryId), "남의카테고리");
        JsonNode body = body(request);
        assertThat(body.propertyNames()).containsExactly("categories");
        assertThat(body.get("categories").propertyNames()).containsExactlyInAnyOrder("EXPENSE", "INCOME");
        assertThat(strings(body.get("categories").get("EXPENSE"))).contains("식비", "내전용지출")
                .doesNotContain("내전용수입");
        assertThat(strings(body.get("categories").get("INCOME"))).contains("내전용수입").doesNotContain("내전용지출");
        assertThat(numericProperties(body)).isEmpty();
        assertThat(ai.transactionActive).containsExactly(false);
    }

    @Test
    void makesOneCandidateOfRowOne() {
        long categoryId = addCategory(userId, EXPENSE, "영수증분류", 500);
        ai.receipt(new ReceiptAnswer("2026-12-01", "12,000원", "EXPENSE", "영수증분류", "행복마트 우유 외 2건", "신용카드"));

        assertThat(candidates(new ReceiptContent(JPEG))).containsExactly(new UploadCandidate(1, EXPENSE,
                LocalDate.of(2026, 12, 1), 12000L, categoryId, true, "행복마트 우유 외 2건", "신용카드", List.of(), null));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  "})
    void isNotAReceiptWhenDateAndAmountAreBothMissing(String missing) {
        ai.receipt(new ReceiptAnswer(missing, missing, "EXPENSE", "식비", "풍경 사진", null));

        List<UploadCandidate> result = candidates(new ReceiptContent(JPEG));

        assertThat(ai.requests).hasSize(1);
        assertThat(result).isEmpty();
    }

    @Test
    void keepsTheCandidateWithAnErrorWhenOnlyOneOfDateAndAmountIsMissing() {
        ai.receipt(new ReceiptAnswer("2026-12-01", null, null, null, null, null));

        assertThat(candidates(new ReceiptContent(JPEG))).containsExactly(new UploadCandidate(1, null,
                LocalDate.of(2026, 12, 1), null, null, false, null, null, List.of(error("amount", NO_AMOUNT)), null));

        ai.receipt(new ReceiptAnswer(null, "500", null, null, null, null));

        assertThat(candidates(new ReceiptContent(JPEG))).containsExactly(new UploadCandidate(1, null, null, 500L, null,
                false, null, null, List.of(error("ledgerDate", NO_DATE)), null));
    }

    @Test
    void unreadableValuesBecomeNullWithAnError() {
        ai.receipt(new ReceiptAnswer("12월 삼일", "1200.5", "지출일까", "식비", "  ", "  "));

        assertThat(candidates(new ReceiptContent(JPEG))).singleElement().satisfies(candidate -> {
            assertThat(candidate.ledgerDate()).isNull();
            assertThat(candidate.amount()).isNull();
            // 유형을 정하지 못하면 카테고리도 정하지 못하며 오류가 아니다
            assertThat(candidate.type()).isNull();
            assertThat(candidate.categoryId()).isNull();
            assertThat(candidate.categoryRecommended()).isFalse();
            assertThat(candidate.memo()).isNull();
            assertThat(candidate.paymentMethod()).isNull();
            assertThat(candidate.errors()).containsExactlyInAnyOrder(
                    error("ledgerDate", "'12월 삼일'은 날짜로 읽을 수 없습니다."),
                    error("amount", "'1200.5'는 금액으로 읽을 수 없습니다."));
        });
    }

    @ParameterizedTest
    @CsvSource({
            "1999-12-31, 0, 금액은 0원보다 커야 합니다.",
            "2100-01-01, -500, 금액은 0원보다 커야 합니다.",
            "1999-12-31, 10000000001, 금액은 100억 원 이하로 입력해주세요."})
    void outOfRangeValuesAreKeptWithAnError(String date, long amount, String reason) {
        ai.receipt(new ReceiptAnswer(date, String.valueOf(amount), null, null, null, null));

        assertThat(candidates(new ReceiptContent(JPEG))).singleElement().satisfies(candidate -> {
            assertThat(candidate.ledgerDate()).isEqualTo(LocalDate.parse(date));
            assertThat(candidate.amount()).isEqualTo(amount);
            assertThat(candidate.errors()).containsExactlyInAnyOrder(
                    error("ledgerDate", DATE_RANGE), error("amount", reason));
        });
    }

    @ParameterizedTest
    @CsvSource({"2000-01-01, 1", "2099-12-31, 10000000000"})
    void boundaryValuesHaveNoError(String date, long amount) {
        ai.receipt(new ReceiptAnswer(date, String.valueOf(amount), "INCOME", null, null, null));

        assertThat(candidates(new ReceiptContent(JPEG))).containsExactly(new UploadCandidate(1, INCOME,
                LocalDate.parse(date), amount, null, false, null, null, List.of(), null));
    }

    @Test
    void cutsMemoTo200AndPaymentMethodTo30WithoutAnError() {
        ai.receipt(new ReceiptAnswer("2026-12-01", "1000", null, null, "가".repeat(200) + "나",
                "다".repeat(30) + "라"));

        assertThat(candidates(new ReceiptContent(JPEG))).singleElement().satisfies(candidate -> {
            assertThat(candidate.memo()).isEqualTo("가".repeat(200));
            assertThat(candidate.paymentMethod()).isEqualTo("다".repeat(30));
            assertThat(candidate.errors()).isEmpty();
        });
    }
}
