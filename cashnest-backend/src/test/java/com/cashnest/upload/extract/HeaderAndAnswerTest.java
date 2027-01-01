package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.cashnest.category.domain.CategoryType;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.SheetRow;
import com.cashnest.upload.file.SpreadsheetContent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

/** BE가 정한 열과 AI의 답을 합치는 규칙. 모든 값은 가상이다. */
class HeaderAndAnswerTest extends ExtractorTestSupport {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    // ---- 금액 열 하나로 확정한 표 ----

    @Test
    void readsTheColumnsDecidedByTitlesWhenTheAnswerChoosesOthers() {
        ai.columns(single("C", "D", null, null, null, "ALL_EXPENSE", null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", "예정일", "포인트"),
                sheetRow(2, "2026-12-01", "100", "2027-01-15", "7")));

        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::type)
                .containsExactly(tuple(DAY, 100L, EXPENSE));
        assertThat(ai.requests).hasSize(1);
    }

    @Test
    void appliesTheTypeColumnOfTheAnswer() {
        ai.columns(new ColumnsAnswer(1, null, null, "C", null, null, "TYPE_COLUMN", List.of("취소"), List.of("승인"),
                null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", "구분"),
                sheetRow(2, "2026-12-01", "100", "승인"),
                sheetRow(3, "2026-12-01", "200", "취소")));

        assertThat(result).extracting(UploadCandidate::type).containsExactly(EXPENSE, INCOME);
    }

    @Test
    void appliesAllExpenseOfTheAnswer() {
        ai.columns(single(null, null, null, null, null, "ALL_EXPENSE", null));

        assertThat(candidates(signSheet())).extracting(UploadCandidate::type).containsExactly(null, EXPENSE);
    }

    @ParameterizedTest
    @CsvSource({"EXPENSE, EXPENSE, INCOME", "INCOME, INCOME, EXPENSE"})
    void appliesSignWhenTheAnswerChoosesTheSameAmountColumn(String negativeType, CategoryType negative,
                                                            CategoryType positive) {
        ai.columns(single("A", "B", null, null, null, "SIGN", negativeType));

        assertThat(candidates(signSheet())).extracting(UploadCandidate::type).containsExactly(negative, positive);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"C", "A", "Z", "null"})
    void leavesTheTypeEmptyForSignWithAnotherAmountColumn(String amount) {
        ai.columns(single("A", amount, null, null, null, "SIGN", "EXPENSE"));

        assertThat(candidates(sheet(
                sheetRow(1, "날짜", "금액", "포인트"),
                sheetRow(2, "2026-12-01", "-1,000", "1"),
                sheetRow(3, "2026-12-01", "2000", "2"))))
                .extracting(UploadCandidate::type, UploadCandidate::amount)
                .containsExactly(tuple(null, 1000L), tuple(null, 2000L));
    }

    @ParameterizedTest
    @ValueSource(strings = {"WITHDRAWAL_DEPOSIT", "UNKNOWN"})
    void leavesTheTypeEmptyWhenTheAnswerSaysSplitOrUnknown(String typeRule) {
        ai.columns(new ColumnsAnswer(1, "A", null, null, null, null, typeRule, null, null, "B", "C", null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", "포인트"),
                sheetRow(2, "2026-12-01", "100", "")));

        assertThat(result).extracting(UploadCandidate::amount, UploadCandidate::type)
                .containsExactly(tuple(100L, null));
    }

    @Test
    void fillsOnlyTheMemoAndPaymentMethodThatTitlesDidNotDecide() {
        ai.columns(single("A", "B", "D", "D", null, "ALL_EXPENSE", null));

        // 메모는 적요로 정해졌고 결제수단은 제목을 모른다
        assertThat(candidates(sheet(
                sheetRow(1, "날짜", "금액", "적요", "수단"),
                sheetRow(2, "2026-12-01", "100", "행복식당", "가상카드"))))
                .extracting(UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple("행복식당", "가상카드"));

        ai.columns(single("A", "B", "C", "D", null, "ALL_EXPENSE", null));
        assertThat(candidates(sheet(
                sheetRow(1, "날짜", "금액", "가게", "결제카드", "비고"),
                sheetRow(2, "2026-12-01", "100", "달빛카페", "가상카드", "비고값"))))
                .extracting(UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple("달빛카페", "가상카드"));
    }

    @Test
    void usesThePaymentColumnDecidedByTheTitle() {
        ai.columns(single("A", "B", null, "C", null, "ALL_EXPENSE", null));

        assertThat(candidates(sheet(
                sheetRow(1, "날짜", "금액", "수단", "결제카드"),
                sheetRow(2, "2026-12-01", "100", "다른값", "가상카드"))))
                .extracting(UploadCandidate::paymentMethod).containsExactly("가상카드");
    }

    @Test
    void dropsAnswersPointingAtAColumnDecidedAsAnotherItem() {
        ai.columns(single("A", "B", "A", "B", null, "ALL_EXPENSE", null));

        assertThat(candidates(sheet(
                sheetRow(1, "날짜", "금액"),
                sheetRow(2, "2026-12-01", "100"))))
                .extracting(UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple(null, null));

        // 메모로 정한 열을 유형 열과 결제수단 열로 답한다
        ai.columns(new ColumnsAnswer(1, "A", "B", "C", null, "C", "TYPE_COLUMN", List.of("수입"), List.of("지출"), null,
                null, null));
        assertThat(candidates(sheet(
                sheetRow(1, "날짜", "금액", "적요"),
                sheetRow(2, "2026-12-01", "100", "지출"))))
                .extracting(UploadCandidate::memo, UploadCandidate::paymentMethod, UploadCandidate::type)
                .containsExactly(tuple("지출", null, null));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(ints = {2, 9})
    void dropsTheWholeAnswerForAnotherHeaderRowOfASingleAmountColumn(Integer headerRow) {
        ai.columns(new ColumnsAnswer(headerRow, "A", "B", "C", "D", "E", "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", "구분", "가게", "수단", "적요"),
                sheetRow(2, "2026-12-01", "100", "승인", "달빛카페", "가상카드", "행복식당")));

        assertThat(result).extracting(UploadCandidate::rowNumber, UploadCandidate::type, UploadCandidate::memo,
                        UploadCandidate::paymentMethod)
                .containsExactly(tuple(2, null, "행복식당", null));
    }

    // ---- 출금·입금으로 확정한 표 ----

    @ParameterizedTest(name = "typeRule={1}, headerRow={0}")
    @CsvSource(nullValues = "null", value = {
            "1, ALL_EXPENSE", "1, SIGN", "1, TYPE_COLUMN", "1, UNKNOWN", "2, ALL_EXPENSE", "null, ALL_EXPENSE"})
    void keepsSplitColumnsWhateverTheAnswerSays(Integer headerRow, String typeRule) {
        ai.columns(new ColumnsAnswer(headerRow, "D", "B", "D", "D", null, typeRule, List.of(), List.of(), "C", "B",
                "EXPENSE"));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "거래일", "출금", "입금", "비고"),
                sheetRow(2, "2026-12-01", "100", "", "비고값"),
                sheetRow(3, "2026-12-02", "", "200", "비고값")));

        assertThat(result).extracting(UploadCandidate::rowNumber, UploadCandidate::amount, UploadCandidate::type)
                .containsExactly(tuple(2, 100L, EXPENSE), tuple(3, 200L, INCOME));
        // AI가 같은 머리글 행을 답했을 때만 메모를 가져온다
        assertThat(result).extracting(UploadCandidate::memo)
                .containsOnly(Integer.valueOf(1).equals(headerRow) ? "비고값" : null);
    }

    // ---- 항상 제외하는 열 ----

    @ParameterizedTest
    @ValueSource(strings = {"잔액", "승인번호", "이용시간"})
    void leavesThePaymentMethodEmptyWhenTheAnswerChoosesAnExcludedColumn(String title) {
        ai.columns(single("A", "B", null, "C", null, "ALL_EXPENSE", null));

        assertThat(candidates(sheet(
                sheetRow(1, "날짜", "금액", title),
                sheetRow(2, "2026-12-01", "100", "123456"))))
                .extracting(UploadCandidate::paymentMethod).containsExactly((String) null);
    }

    @Test
    void dropsAnExcludedTypeColumn() {
        ai.columns(new ColumnsAnswer(1, "A", "B", "C", null, null, "TYPE_COLUMN", List.of("1"), List.of("2"), null,
                null, null));

        assertThat(candidates(sheet(
                sheetRow(1, "일자", "액수", "승인번호"),
                sheetRow(2, "2026-12-01", "100", "1"))))
                .extracting(UploadCandidate::type).containsExactly((CategoryType) null);
    }

    @ParameterizedTest(name = "날짜={0}, 금액={1}, 기준={2}, 출금={3}, 입금={4}")
    @CsvSource(nullValues = "null", value = {
            "C, B, ALL_EXPENSE, null, null",
            "A, C, ALL_EXPENSE, null, null",
            "A, null, WITHDRAWAL_DEPOSIT, C, B",
            "A, null, WITHDRAWAL_DEPOSIT, B, C"})
    void doesNotRecognizeARequiredColumnThatIsExcluded(String date, String amount, String typeRule,
                                                       String withdrawal, String deposit) {
        ai.columns(new ColumnsAnswer(1, date, amount, null, null, null, typeRule, null, null, withdrawal, deposit,
                null));

        assertThat(extract(sheet(
                sheetRow(1, "일자", "액수", "잔액"),
                sheetRow(2, "2026-12-01", "100", "20261201"))))
                .isInstanceOf(Extraction.ColumnsNotRecognized.class);
    }

    // ---- 범위 검사 ----

    @Test
    void doesNotCheckTheRangeOfAnswersForItemsDecidedByTitles() {
        ai.columns(new ColumnsAnswer(1, "Z", "Z", null, "Z", "Z", "ALL_EXPENSE", null, null, "Z", "Z", null));

        assertThat(candidates(sheet(
                sheetRow(1, "날짜", "금액", "적요", "결제카드"),
                sheetRow(2, "2026-12-01", "100", "행복식당", "가상카드"))))
                .extracting(UploadCandidate::amount, UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple(100L, "행복식당", "가상카드"));
    }

    @Test
    void doesNotCheckTheRangeOfADroppedAnswer() {
        ai.columns(new ColumnsAnswer(2, "Z", "Z", "Z", "Z", "Z", "ALL_EXPENSE", null, null, "Z", "Z", null));

        assertThat(candidates(sheet(
                sheetRow(1, "날짜", "금액"),
                sheetRow(2, "2026-12-01", "100"))))
                .extracting(UploadCandidate::amount).containsExactly(100L);
    }

    // 'C'는 두 열짜리 표의 마지막 열 바로 오른쪽이다
    @ParameterizedTest(name = "{0}={1}")
    @CsvSource({"memo, 결제 수단", "memo, C", "memo, Z", "paymentMethod, 결제 수단", "paymentMethod, C",
            "paymentMethod, Z"})
    void leavesOnlyTheOptionalItemEmptyWhenTheAnswerIsOutsideAConfirmedTable(String slot, String column) {
        ai.columns(single("A", "B", slot.equals("memo") ? column : null, slot.equals("memo") ? null : column, null,
                "ALL_EXPENSE", null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액"),
                sheetRow(2, "2026-12-01", "100")));

        assertThat(result)
                .extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::type,
                        UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple(DAY, 100L, EXPENSE, null, null));
        assertThat(result.get(0).errors()).isEmpty();
    }

    @ParameterizedTest(name = "memo={0}, paymentMethod={1}")
    @CsvSource(nullValues = "null", value = {
            "가맹점, Z, null, null",
            "Z, D, null, 가상카드",
            "C, 결제 수단, 달빛카페, null"})
    void keepsTheOtherOptionalValueWhenOneAnswerIsOutsideTheTable(String memo, String paymentMethod,
                                                                  String expectedMemo, String expectedPayment) {
        ai.columns(single("A", "B", memo, paymentMethod, null, "ALL_EXPENSE", null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", "가게", "수단"),
                sheetRow(2, "2026-12-01", "100", "달빛카페", "가상카드")));

        assertThat(result).extracting(UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple(expectedMemo, expectedPayment));
        assertThat(result.get(0).errors()).isEmpty();
    }

    // 'F'는 다섯 열짜리 표의 마지막 열 바로 오른쪽이다
    @ParameterizedTest(name = "memo={0}, paymentMethod={1}")
    @CsvSource(nullValues = "null", value = {
            "결제 수단, E, null, 가상카드",
            "F, E, null, 가상카드",
            "Z, E, null, 가상카드",
            "D, 결제 수단, 달빛카페, null",
            "D, F, 달빛카페, null",
            "D, Z, 달빛카페, null"})
    void keepsTheOtherOptionalValueOfASplitTableWhenOneAnswerIsOutsideTheTable(String memo, String paymentMethod,
                                                                               String expectedMemo,
                                                                               String expectedPayment) {
        ai.columns(single(null, null, memo, paymentMethod, null, "ALL_EXPENSE", null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "거래일", "출금", "입금", "가게", "수단"),
                sheetRow(2, "2026-12-01", "100", "", "달빛카페", "가상카드"),
                sheetRow(3, "2026-12-02", "", "200", "달빛카페", "가상카드")));

        // 메모가 있으면 카테고리 추천도 요청하므로 열 질문만 센다
        assertThat(ai.requests).filteredOn(request -> request.resultType() == ColumnsAnswer.class).hasSize(1);
        assertThat(result)
                .extracting(UploadCandidate::amount, UploadCandidate::type, UploadCandidate::memo,
                        UploadCandidate::paymentMethod)
                .containsExactly(
                        tuple(100L, EXPENSE, expectedMemo, expectedPayment),
                        tuple(200L, INCOME, expectedMemo, expectedPayment));
        assertThat(result).allSatisfy(candidate -> assertThat(candidate.errors()).isEmpty());
    }

    // 표 너비는 머리글을 찾는 앞쪽 15행이 아니라 읽은 전체 행으로 정한다
    @Test
    void usesAColumnThatOnlyARowAfterTheSampleHas() {
        ai.columns(single("A", "B", null, "C", null, "ALL_EXPENSE", null));
        List<SheetRow> rows = new ArrayList<>();
        rows.add(sheetRow(1, "날짜", "금액"));
        IntStream.rangeClosed(2, 15).forEach(i -> rows.add(sheetRow(i, "2026-12-01", "100")));
        rows.add(sheetRow(16, "2026-12-01", "100", "가상카드"));

        List<UploadCandidate> result = candidates(new SpreadsheetContent(rows));

        assertThat(row(result, 16).paymentMethod()).isEqualTo("가상카드");
        assertThat(row(result, 2).paymentMethod()).isNull();
    }

    @Test
    void readsACardStatementWhoseAnswerNamesAPaymentColumnThatDoesNotExist() {
        ai.columns(single("이용일", "이용금액", "가맹점명", "결제 수단", null, "UNKNOWN", null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "이용일", "가맹점명", "이용금액", "할부개월", "승인번호"),
                sheetRow(2, "2026-12-01", "행복식당", "12,000", "일시불", "10000001"),
                sheetRow(3, "2026-12-02", "달빛카페", "4,500", "일시불", "10000002"),
                sheetRow(4, "2026-12-03", "가상마트", "33,000", "3", "10000003"),
                sheetRow(5, "2026-12-04", "푸른서점", "18,000", "일시불", "10000004"),
                sheetRow(6, "2026-12-05", "바람약국", "7,000", "일시불", "10000005")));

        assertThat(result)
                .extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::type,
                        UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(
                        tuple(LocalDate.of(2026, 12, 1), 12000L, null, "행복식당", null),
                        tuple(LocalDate.of(2026, 12, 2), 4500L, null, "달빛카페", null),
                        tuple(LocalDate.of(2026, 12, 3), 33000L, null, "가상마트", null),
                        tuple(LocalDate.of(2026, 12, 4), 18000L, null, "푸른서점", null),
                        tuple(LocalDate.of(2026, 12, 5), 7000L, null, "바람약국", null));
        assertThat(result).allSatisfy(candidate -> assertThat(candidate.errors()).isEmpty());
    }

    @ParameterizedTest(name = "{0}={1}")
    @CsvSource({"memo, 결제 수단", "memo, C", "memo, Z", "paymentMethod, 결제 수단", "paymentMethod, C",
            "paymentMethod, Z"})
    void checksTheRangeOfTheOptionalAnswersWhenTheHeaderIsNotConfirmed(String slot, String column) {
        ai.columns(single("A", "B", slot.equals("memo") ? column : null, slot.equals("memo") ? null : column, null,
                "ALL_EXPENSE", null));

        assertThat(extract(sheet(
                sheetRow(1, "날짜", "액수"),
                sheetRow(2, "2026-12-01", "100"))))
                .isInstanceOf(Extraction.ColumnsNotRecognized.class);
    }

    // ---- 표 밖의 유형 열 ----

    @ParameterizedTest(name = "typeColumn={0}, typeRule={1}")
    @CsvSource(nullValues = "null", value = {
            "구분, TYPE_COLUMN, null",
            "Z, TYPE_COLUMN, null",
            "구분, ALL_EXPENSE, EXPENSE",
            "Z, ALL_EXPENSE, EXPENSE"})
    void neverFailsForATypeColumnOutsideAConfirmedTable(String typeColumn, String typeRule, CategoryType expected) {
        ai.columns(new ColumnsAnswer(1, "A", "B", typeColumn, null, null, typeRule, List.of("수입"), List.of("지출"),
                null, null, null));

        assertThat(candidates(sheet(
                sheetRow(1, "날짜", "금액"),
                sheetRow(2, "2026-12-01", "100"))))
                .extracting(UploadCandidate::amount, UploadCandidate::type)
                .containsExactly(tuple(100L, expected));
    }

    @ParameterizedTest
    @ValueSource(strings = {"구분", "Z"})
    void usesTheSplitColumnsWhateverTheTypeColumnOutsideTheTableSays(String typeColumn) {
        ai.columns(new ColumnsAnswer(1, null, null, typeColumn, null, null, "TYPE_COLUMN", List.of("수입"),
                List.of("지출"), null, null, null));

        assertThat(candidates(sheet(
                sheetRow(1, "거래일", "출금", "입금"),
                sheetRow(2, "2026-12-01", "100", ""),
                sheetRow(3, "2026-12-02", "", "200"))))
                .extracting(UploadCandidate::type).containsExactly(EXPENSE, INCOME);
    }

    // ---- 머리글을 확정하지 못한 표 ----

    @Test
    void usesTheDateColumnOfTheAnswerWhenTheHeaderIsNotConfirmed() {
        ai.columns(single("C", "B", null, null, null, "ALL_EXPENSE", null));

        assertThat(candidates(sheet(
                sheetRow(1, "거래일", "액수", "예정일"),
                sheetRow(2, "2026-12-01", "100", "2027-01-15"))))
                .extracting(UploadCandidate::ledgerDate).containsExactly(LocalDate.of(2027, 1, 15));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "  ", "null", " NuLl ", "C"})
    void usesTheOnlyDateTitleWhenTheAnswerHasNoDateColumn(String date) {
        ai.columns(single(date, "B", null, null, null, "ALL_EXPENSE", null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "거래일", "액수", "잔액", "적요"),
                sheetRow(2, "2026-12-01", "100", "9,000", "행복식당")));

        // 머리글을 확정하지 못하면 메모는 AI의 답만 쓴다
        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::memo)
                .containsExactly(tuple(DAY, 100L, null));
    }

    @Test
    void doesNotGuessTheDateColumnAmongTwoDateTitles() {
        ai.columns(single(null, "B", null, null, null, "ALL_EXPENSE", null));

        assertThat(extract(sheet(
                sheetRow(1, "거래일", "액수", "승인일"),
                sheetRow(2, "2026-12-01", "100", "2026-12-01"))))
                .isInstanceOf(Extraction.ColumnsNotRecognized.class);
    }

    // ---- 값 확인 ----

    @ParameterizedTest(name = "읽을 수 없는 열={0}")
    @CsvSource({"날짜", "금액"})
    void doesNotAskAgainWhenADecidedColumnIsOnlyHalfReadable(String broken) {
        // AI는 모두 읽히는 다른 열을 답한다
        ai.columns(single("C", "D", null, null, null, "ALL_EXPENSE", null));
        boolean date = broken.equals("날짜");

        Extraction result = extract(sheet(
                sheetRow(1, "날짜", "금액", "예정일", "포인트"),
                sheetRow(2, "2026-12-01", "100", "2027-01-15", "7"),
                sheetRow(3, date ? "모름" : "2026-12-02", date ? "200" : "모름", "2027-01-15", "8")));

        assertThat(result).isInstanceOf(Extraction.ColumnsNotRecognized.class);
        assertThat(ai.requests).hasSize(1);
    }

    @Test
    void doesNotAskAtAllWhenSplitColumnsAreOnlyHalfReadable() {
        Extraction result = extract(sheet(
                sheetRow(1, "거래일", "출금", "입금", "적요"),
                sheetRow(2, "2026-12-01", "100", "", "가"),
                sheetRow(3, "2026-12-02", "", "모름", "나")));

        assertThat(result).isInstanceOf(Extraction.ColumnsNotRecognized.class);
        assertThat(ai.requests).isEmpty();
    }

    // ---- 도움 ----

    /** 머리글 행을 1로 답하고 출금·입금 열은 답하지 않는다. */
    private static ColumnsAnswer single(String date, String amount, String memo, String paymentMethod,
                                        String typeColumn, String typeRule, String negativeType) {
        return new ColumnsAnswer(1, date, amount, typeColumn, memo, paymentMethod, typeRule, null, null, null, null,
                negativeType);
    }

    private static SpreadsheetContent signSheet() {
        return sheet(sheetRow(1, "날짜", "금액"), sheetRow(2, "2026-12-01", "-1,000"),
                sheetRow(3, "2026-12-01", "2000"));
    }
}
