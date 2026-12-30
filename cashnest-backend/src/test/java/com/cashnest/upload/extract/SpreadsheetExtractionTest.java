package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.cashnest.category.domain.CategoryType;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.SheetRow;
import com.cashnest.upload.file.SpreadsheetContent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** 다른 양식의 엑셀·CSV를 AI가 알려준 열로 읽는 규칙. */
class SpreadsheetExtractionTest extends ExtractorTestSupport {

    // ---- 행 읽기 ----

    @Test
    void readsEveryRowAfterTheHeaderWithTheColumnsOfTheAnswer() {
        ai.columns(new ColumnsAnswer(2, "A", "B", "C", "D", "E", "TYPE_COLUMN", List.of("취소"), List.of("승인"), null,
                null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "가상카드 이용내역"),
                sheetRow(2, "이용일", "이용금액", "구분", "가맹점명", "결제카드"),
                sheetRow(3, "2026-12-01", "12,000", "승인", "행복식당 2호점", "체크카드"),
                sheetRow(5, "2026.12.02", "5000원", "취소", "달빛카페", ""),
                sheetRow(6, "2026-12-03", "700", "보류", "", "")));

        assertThat(result).containsExactly(
                new UploadCandidate(3, EXPENSE, LocalDate.of(2026, 12, 1), 12000L, null, false, "행복식당 2호점",
                        "체크카드", List.of(), null),
                new UploadCandidate(5, INCOME, LocalDate.of(2026, 12, 2), 5000L, null, false, "달빛카페", null,
                        List.of(), null),
                new UploadCandidate(6, null, LocalDate.of(2026, 12, 3), 700L, null, false, null, null, List.of(),
                        null));
    }

    @Test
    void skipsRowsWithoutBothDateAndAmountAndKeepsRowsWithOne() {
        ai.columns(columns(3, "A", "B", "C", "UNKNOWN", null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "2026-11-30", "999", "머리글 위의 제목"),
                sheetRow(3, "날짜", "금액", "가게"),
                sheetRow(4, "2026-12-01", "1000", "가"),
                sheetRow(5, "", "", "안내문"),
                sheetRow(6, "", "3000", "소계"),
                sheetRow(7, "2026-12-02", "", "금액 없음"),
                sheetRow(8, "2026-12-03", "2000", "나"),
                sheetRow(9, "", "4000"),
                sheetRow(10, "2026-12-04", "100", "다")));

        assertThat(result).extracting(UploadCandidate::rowNumber).containsExactly(4, 6, 7, 8, 9, 10);
        assertThat(row(result, 6).errors()).containsExactly(error("ledgerDate", NO_DATE));
        assertThat(row(result, 7).errors()).containsExactly(error("amount", NO_AMOUNT));
        assertThat(row(result, 9).memo()).isNull();
    }

    @Test
    void readsColumnsBeyondZ() {
        List<String> header = new ArrayList<>();
        List<String> data = new ArrayList<>();
        for (int i = 0; i < 28; i++) {
            header.add("열");
            data.add("");
        }
        data.set(26, "2026-12-01");
        data.set(27, "1500");
        ai.columns(columns(1, "AA", "AB", null, "UNKNOWN", null));

        List<UploadCandidate> result = candidates(new SpreadsheetContent(
                List.of(new SheetRow(1, header), new SheetRow(2, data))));

        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount)
                .containsExactly(tuple(LocalDate.of(2026, 12, 1), 1500L));
        assertThat(strings(body(ai.requests.get(0)).get("rows").get(1).get("cells")))
                .contains("AA=9999-99-99", "AB=9999");
    }

    @Test
    void checksValuesAgainAndKeepsThemWithErrors() {
        ai.columns(basic("ALL_EXPENSE", null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", "가게"),
                sheetRow(2, "12월 삼일", "오천원", "가"),
                sheetRow(3, "1999-12-31", "0", "나"),
                sheetRow(4, "2100-01-01", "10000000001", "다"),
                sheetRow(5, "2000-01-01", "1", "라"),
                sheetRow(6, "2099-12-31", "10000000000", "마")));

        assertThat(row(result, 2).ledgerDate()).isNull();
        assertThat(row(result, 2).amount()).isNull();
        assertThat(row(result, 2).errors()).containsExactlyInAnyOrder(
                error("ledgerDate", "'12월 삼일'은 날짜로 읽을 수 없습니다."),
                error("amount", "'오천원'은 금액으로 읽을 수 없습니다."));
        assertThat(row(result, 3).amount()).isZero();
        assertThat(row(result, 3).errors()).containsExactlyInAnyOrder(error("ledgerDate", DATE_RANGE),
                error("amount", AMOUNT_TOO_SMALL));
        assertThat(row(result, 4).ledgerDate()).isEqualTo(LocalDate.of(2100, 1, 1));
        assertThat(row(result, 4).amount()).isEqualTo(10_000_000_001L);
        assertThat(row(result, 4).errors()).containsExactlyInAnyOrder(error("ledgerDate", DATE_RANGE),
                error("amount", AMOUNT_TOO_LARGE));
        assertThat(row(result, 5).errors()).isEmpty();
        assertThat(row(result, 6).errors()).isEmpty();
    }

    @Test
    void longMemoAndPaymentMethodAreErrorsAndKeptUpTo1000() {
        ai.columns(new ColumnsAnswer(1, "A", "B", null, "C", "D", "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", "가게", "수단"),
                sheetRow(2, "2026-12-01", "100", "가".repeat(200), "나".repeat(30)),
                sheetRow(3, "2026-12-01", "100", "가".repeat(201), "나".repeat(31)),
                sheetRow(4, "2026-12-01", "100", "가".repeat(1001), "나".repeat(1001))));

        assertThat(row(result, 2).errors()).isEmpty();
        assertThat(row(result, 3).memo()).isEqualTo("가".repeat(201));
        assertThat(row(result, 3).paymentMethod()).isEqualTo("나".repeat(31));
        assertThat(row(result, 3).errors()).containsExactlyInAnyOrder(error("memo", MEMO_TOO_LONG),
                error("paymentMethod", PAYMENT_TOO_LONG));
        assertThat(row(result, 4).memo()).isEqualTo("가".repeat(1000));
        assertThat(row(result, 4).paymentMethod()).isEqualTo("나".repeat(1000));
    }

    // ---- 유형 ----

    @ParameterizedTest
    @CsvSource({"EXPENSE, EXPENSE, INCOME", "INCOME, INCOME, EXPENSE"})
    void signRuleFollowsTheMeaningOfNegativeFromTheAnswer(String negativeType, CategoryType negative,
                                                          CategoryType positive) {
        ai.columns(basic("SIGN", negativeType));

        assertThat(candidates(signSheet())).extracting(UploadCandidate::type, UploadCandidate::amount)
                .containsExactly(tuple(negative, 1000L), tuple(positive, 2000L));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "모름"})
    void signRuleWithoutAMeaningLeavesTheTypeEmpty(String negativeType) {
        ai.columns(basic("SIGN", negativeType));

        assertThat(candidates(signSheet())).extracting(UploadCandidate::type, UploadCandidate::amount,
                UploadCandidate::errors).containsExactly(tuple(null, 1000L, List.of()), tuple(null, 2000L, List.of()));
    }

    @Test
    void allExpenseRuleLeavesNegativeAmountsUndecided() {
        ai.columns(basic("ALL_EXPENSE", null));

        assertThat(candidates(signSheet())).extracting(UploadCandidate::type, UploadCandidate::amount,
                UploadCandidate::errors).containsExactly(tuple(null, 1000L, List.of()),
                        tuple(EXPENSE, 2000L, List.of()));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"UNKNOWN", "엉뚱한 값", "TYPE_COLUMN"})
    void typeIsNullWhenItCannotBeDecided(String typeRule) {
        // TYPE_COLUMN인데 유형 열이 없는 경우를 포함한다
        ai.columns(basic(typeRule, null));

        assertThat(candidates(signSheet())).extracting(UploadCandidate::type, UploadCandidate::errors)
                .containsExactly(tuple(null, List.of()), tuple(null, List.of()));
    }

    @Test
    void typeColumnWithNullValueListsLeavesTheTypeEmpty() {
        ai.columns(new ColumnsAnswer(1, "A", "B", "C", null, null, "TYPE_COLUMN", null, Arrays.asList(null, "지출"),
                null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", "구분"),
                sheetRow(2, "2026-12-01", "100", "수입"),
                sheetRow(3, "2026-12-01", "100", "지출"),
                sheetRow(4, "2026-12-01", "100", "")));

        assertThat(result).extracting(UploadCandidate::type).containsExactly(null, EXPENSE, null);
    }

    // ---- 출금·입금 열 ----

    @Test
    void withdrawalAndDepositColumnsDecideAmountAndType() {
        ai.columns(withdrawalDeposit("B", "C"));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "거래일", "출금", "입금", "적요"),
                sheetRow(2, "2026-12-01", "1,000", "", "출금만"),
                sheetRow(3, "2026-12-02", "", "2000", "입금만"),
                sheetRow(4, "2026-12-03", "3000", "0", "입금 0"),
                sheetRow(5, "2026-12-04", "0", "4000", "출금 0"),
                sheetRow(6, "2026-12-05", "500", "600", "둘 다"),
                sheetRow(7, "", "", "", "안내문"),
                sheetRow(8, "2026-12-06", "", "", "금액 없음"),
                sheetRow(9, "", "-700", "", "날짜 없음"),
                sheetRow(10, "2026-12-07", "0", "0", "영원")));

        assertThat(result).extracting(UploadCandidate::rowNumber, UploadCandidate::amount)
                .containsExactly(tuple(2, 1000L), tuple(3, 2000L), tuple(4, 3000L), tuple(5, 4000L), tuple(6, null),
                        tuple(8, null), tuple(9, 700L), tuple(10, 0L));
        // 0원뿐인 마지막 행의 유형은 정하지 않는다
        assertThat(result.subList(0, 7)).extracting(UploadCandidate::type)
                .containsExactly(EXPENSE, INCOME, EXPENSE, INCOME, null, null, EXPENSE);
        assertThat(row(result, 6).errors()).containsExactly(error("amount", NO_AMOUNT));
        assertThat(row(result, 8).errors()).containsExactly(error("amount", NO_AMOUNT));
        assertThat(row(result, 9).errors()).containsExactly(error("ledgerDate", NO_DATE));
        assertThat(row(result, 10).errors()).containsExactly(error("amount", AMOUNT_TOO_SMALL));
    }

    @Test
    void amountRatioCountsBothColumnsTogether() {
        ai.columns(withdrawalDeposit("B", "C"));
        SheetRow header = sheetRow(1, "거래일", "출금", "입금");

        // 금액이 있는 3행 중 2행이 읽힌다
        assertThat(extract(sheet(header, sheetRow(2, "2026-12-01", "100", ""), sheetRow(3, "2026-12-01", "", "200"),
                sheetRow(4, "2026-12-01", "모름", ""), sheetRow(5, "2026-12-01", "", ""))))
                .isInstanceOfSatisfying(Extraction.Extracted.class,
                        extracted -> assertThat(extracted.candidates()).hasSize(4));
        // 2행 중 1행은 정확히 절반이다
        assertThat(extract(sheet(header, sheetRow(2, "2026-12-01", "100", ""), sheetRow(3, "2026-12-01", "", "모름"))))
                .isInstanceOf(Extraction.ColumnsNotRecognized.class);
    }

    // ---- 열 확인 ----

    @ParameterizedTest
    @CsvSource({
            "1, 0, true", "2, 1, true", "3, 2, true",
            "1, 1, false", "2, 2, false", "1, 2, false", "0, 1, false", "0, 0, false"})
    void dateColumnMustBeReadableInMoreThanHalf(int readable, int unreadable, boolean recognized) {
        ai.columns(basic("UNKNOWN", null));
        List<String> dates = new ArrayList<>();
        dates.addAll(java.util.Collections.nCopies(readable, "2026-12-01"));
        dates.addAll(java.util.Collections.nCopies(unreadable, "모름"));
        List<SheetRow> rows = new ArrayList<>(List.of(sheetRow(1, "날짜", "금액")));
        dates.forEach(date -> rows.add(sheetRow(rows.size() + 1, date, "100")));
        // 빈 값은 비율에 넣지 않는다
        for (int i = 0; i < 4; i++) {
            rows.add(sheetRow(rows.size() + 1, "", "100"));
        }

        Extraction result = extract(new SpreadsheetContent(rows));

        assertThat(result).isInstanceOf(recognized ? Extraction.Extracted.class
                : Extraction.ColumnsNotRecognized.class);
    }

    @ParameterizedTest
    @CsvSource({
            "1, 0, true", "2, 1, true", "3, 2, true",
            "1, 1, false", "2, 2, false", "1, 2, false", "0, 1, false", "0, 0, false"})
    void amountColumnMustBeReadableInMoreThanHalf(int readable, int unreadable, boolean recognized) {
        ai.columns(basic("UNKNOWN", null));
        List<String> amounts = new ArrayList<>();
        amounts.addAll(java.util.Collections.nCopies(readable, "100"));
        amounts.addAll(java.util.Collections.nCopies(unreadable, "모름"));
        List<SheetRow> rows = new ArrayList<>(List.of(sheetRow(1, "날짜", "금액")));
        amounts.forEach(amount -> rows.add(sheetRow(rows.size() + 1, "2026-12-01", amount)));
        for (int i = 0; i < 4; i++) {
            rows.add(sheetRow(rows.size() + 1, "2026-12-01", ""));
        }

        Extraction result = extract(new SpreadsheetContent(rows));

        assertThat(result).isInstanceOf(recognized ? Extraction.Extracted.class
                : Extraction.ColumnsNotRecognized.class);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "1, null, B, null",
            "1, A, null, null",
            "1, '', B, null",
            "1, D, B, null",
            "1, A, Z, null",
            "1, 1, B, null",
            "1, A, B, D",
            "1, A, B, ZZZZZZZZZZ",
            "null, A, B, C",
            "0, A, B, C",
            "3, A, B, C"})
    void failsWhenHeaderOrColumnsAreMissingOrOutOfRange(Integer headerRow, String date, String amount,
                                                        String memo) {
        ai.columns(columns(headerRow, date, amount, memo, "UNKNOWN", null));

        Extraction result = extract(sheet(sheetRow(1, "날짜", "금액", "가게"),
                sheetRow(2, "2026-12-01", "100", "가")));

        assertThat(result).isInstanceOf(Extraction.ColumnsNotRecognized.class);
        // 열을 알아보지 못하면 카테고리를 묻지 않는다
        assertThat(ai.requests).hasSize(1);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {"null, C", "B, null", "Z, C", "B, Z"})
    void failsWhenAWithdrawalOrDepositColumnIsMissing(String withdrawal, String deposit) {
        ai.columns(withdrawalDeposit(withdrawal, deposit));

        Extraction result = extract(sheet(sheetRow(1, "거래일", "출금", "입금"),
                sheetRow(2, "2026-12-01", "100", "200")));

        assertThat(result).isInstanceOf(Extraction.ColumnsNotRecognized.class);
    }

    // ---- 겹치는 열 ----

    @Test
    void failsWhenDateAndAmountAreTheSameColumn() {
        ai.columns(overlapping("ALL_EXPENSE", "A", "A", null, null));

        // 20261201은 날짜로도 금액으로도 읽힌다
        Extraction result = extract(sheet(sheetRow(1, "날짜", "금액", "가게"),
                sheetRow(2, "20261201", "100", "가")));

        assertThat(result).isInstanceOf(Extraction.ColumnsNotRecognized.class);
        // 열을 알아보지 못하면 카테고리를 묻지 않는다
        assertThat(ai.requests).hasSize(1);
    }

    @ParameterizedTest(name = "날짜=A, 출금={0}, 입금={1}")
    @CsvSource({"A, B", "B, A", "B, B"})
    void failsWhenDateWithdrawalAndDepositAreNotDistinct(String withdrawal, String deposit) {
        ai.columns(overlapping("WITHDRAWAL_DEPOSIT", "A", null, withdrawal, deposit));

        // 모든 칸이 읽히는 값이어서 겹침 말고는 실패할 이유가 없다
        Extraction result = extract(sheet(sheetRow(1, "거래일", "금액", "적요"),
                sheetRow(2, "20261201", "100", "가")));

        assertThat(result).isInstanceOf(Extraction.ColumnsNotRecognized.class);
        assertThat(ai.requests).hasSize(1);
    }

    @Test
    void ignoresTheUnusedAmountColumnThatEqualsTheWithdrawalColumn() {
        // 실제 모델은 정상 은행 내역에서도 쓰지 않는 금액 열을 출금 열과 같게 답한다
        ai.columns(overlapping("WITHDRAWAL_DEPOSIT", "A", "B", "B", "D"));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "거래일", "출금", "적요", "입금"),
                sheetRow(2, "2026-12-01", "1,000", "행복식당", ""),
                sheetRow(3, "2026-12-02", "", "급여", "2000")));

        assertThat(result).extracting(UploadCandidate::amount, UploadCandidate::type, UploadCandidate::errors)
                .containsExactly(tuple(1000L, EXPENSE, List.of()), tuple(2000L, INCOME, List.of()));
    }

    @ParameterizedTest(name = "날짜=A, 금액=B, 출금={0}, 입금={1}")
    @CsvSource({"A, B", "B, A", "A, A", "B, B"})
    void ignoresUnusedWithdrawalAndDepositColumns(String withdrawal, String deposit) {
        ai.columns(overlapping("ALL_EXPENSE", "A", "B", withdrawal, deposit));

        List<UploadCandidate> result = candidates(sheet(sheetRow(1, "날짜", "금액", "가게"),
                sheetRow(2, "2026-12-01", "100", "가")));

        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::type)
                .containsExactly(tuple(LocalDate.of(2026, 12, 1), 100L, EXPENSE));
    }

    // ---- 도움 ----

    /** 머리글이 1행이고 가게 열이 C다. 가게 이름이 있어 읽기에 성공하면 카테고리를 묻는다. */
    private static ColumnsAnswer overlapping(String typeRule, String date, String amount, String withdrawal,
                                             String deposit) {
        return new ColumnsAnswer(1, date, amount, null, "C", null, typeRule, null, null, withdrawal, deposit, null);
    }

    private static SpreadsheetContent signSheet() {
        return sheet(sheetRow(1, "날짜", "금액", "가게"), sheetRow(2, "2026-12-01", "-1,000", ""),
                sheetRow(3, "2026-12-01", "2000", ""));
    }

    private static ColumnsAnswer columns(Integer headerRow, String date, String amount, String memo, String typeRule,
                                         String negativeType) {
        return new ColumnsAnswer(headerRow, date, amount, null, memo, null, typeRule, null, null, null, null,
                negativeType);
    }

    /** 머리글이 1행이고 A가 날짜, B가 금액이다. 가게 열은 없다. */
    private static ColumnsAnswer basic(String typeRule, String negativeType) {
        return columns(1, "A", "B", null, typeRule, negativeType);
    }

    private static ColumnsAnswer withdrawalDeposit(String withdrawal, String deposit) {
        return new ColumnsAnswer(1, "A", null, null, null, null, "WITHDRAWAL_DEPOSIT", null, null, withdrawal,
                deposit, null);
    }
}
