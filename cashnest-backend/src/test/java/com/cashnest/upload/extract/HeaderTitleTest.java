package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.SheetRow;
import com.cashnest.upload.file.SpreadsheetContent;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * BE가 아는 열 제목으로 머리글과 열을 정하는 규칙. 대역의 기본 답은 모든 값이 null이라, 후보가 만들어지면 BE가 머리글을
 * 확정한 것이다. 모든 값은 가상이다.
 */
class HeaderTitleTest extends ExtractorTestSupport {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    // ---- 아는 제목 ----

    @ParameterizedTest
    @ValueSource(strings = {"날짜", "거래일", "거래일자", "거래일시", "이용일", "이용일자", "이용일시", "승인일", "승인일자",
            "승인일시", "사용일", "사용일자"})
    void knowsDateTitles(String title) {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, title, "금액"),
                sheetRow(2, "2026-12-01", "100")));

        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::errors)
                .containsExactly(tuple(DAY, 100L, List.of()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"금액", "거래금액", "이용금액", "승인금액", "사용금액"})
    void knowsAmountTitles(String title) {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", title),
                sheetRow(2, "2026-12-01", "100")));

        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::type)
                .containsExactly(tuple(DAY, 100L, null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"출금", "출금액", "출금금액", "찾으신금액"})
    void knowsWithdrawalTitles(String title) {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", title, "입금"),
                sheetRow(2, "2026-12-01", "100", "")));

        assertThat(result).extracting(UploadCandidate::amount, UploadCandidate::type)
                .containsExactly(tuple(100L, EXPENSE));
    }

    @ParameterizedTest
    @ValueSource(strings = {"입금", "입금액", "입금금액", "맡기신금액"})
    void knowsDepositTitles(String title) {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "출금", title),
                sheetRow(2, "2026-12-01", "", "200")));

        assertThat(result).extracting(UploadCandidate::amount, UploadCandidate::type)
                .containsExactly(tuple(200L, INCOME));
    }

    @ParameterizedTest
    @ValueSource(strings = {"가맹점", "가맹점명", "이용가맹점", "이용가맹점명", "이용하신곳", "사용처", "내용", "거래내용",
            "기재내용", "메모", "적요"})
    void knowsMemoTitlesAndSkipsTheColumnCallForSplitColumns(String title) {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "출금", "입금", title),
                sheetRow(2, "2026-12-01", "100", "", "행복식당")));

        assertThat(result).extracting(UploadCandidate::memo, UploadCandidate::type)
                .containsExactly(tuple("행복식당", EXPENSE));
        assertThat(columnRequests()).isZero();
    }

    @ParameterizedTest
    @ValueSource(strings = {"결제수단", "결제카드", "카드명"})
    void knowsPaymentMethodTitles(String title) {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", title),
                sheetRow(2, "2026-12-01", "100", "가상카드")));

        assertThat(result).extracting(UploadCandidate::paymentMethod, UploadCandidate::memo)
                .containsExactly(tuple("가상카드", null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"잔액", "거래후잔액", "잔고", "카드번호", "승인번호", "거래시간", "이용시간", "승인시간",
            "잔액(원)", "거래 후 잔액", "할부", "할부개월", "할부 개월", "할부개월(원)"})
    void neverUsesExcludedColumnsEvenWhenTheAnswerChoosesThem(String title) {
        ai.columns(new ColumnsAnswer(1, "A", "B", null, "C", "C", "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", title),
                sheetRow(2, "2026-12-01", "100", "123456")));

        assertThat(result).extracting(UploadCandidate::memo, UploadCandidate::paymentMethod, UploadCandidate::type)
                .containsExactly(tuple(null, null, EXPENSE));
    }

    // ---- 공백과 (원) ----

    @ParameterizedTest
    @ValueSource(strings = {"거래 일자", " 거래일 ", "거래\n일자", "거래\u3000일자", "거래\u00a0일자", "거래일(원)"})
    void ignoresEveryKindOfSpaceAndTheWonSuffixInDateTitles(String title) {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, title, "금액"),
                sheetRow(2, "2026-12-01", "100")));

        assertThat(result).extracting(UploadCandidate::ledgerDate).containsExactly(DAY);
    }

    @ParameterizedTest
    @ValueSource(strings = {"출금(원)", "출금 (원)", "출금( 원 )", "찾으신\u00a0금액", "출금\n(원)"})
    void ignoresEveryKindOfSpaceAndTheWonSuffixInWithdrawalTitles(String title) {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", title, "입금(원)"),
                sheetRow(2, "2026-12-01", "100", "")));

        assertThat(result).extracting(UploadCandidate::amount, UploadCandidate::type)
                .containsExactly(tuple(100L, EXPENSE));
    }

    // ---- 모르는 제목 ----

    @ParameterizedTest
    @ValueSource(strings = {"구분", "거래종류", "일자", "실결제금액", "금액(외화)", "거래일(예정)", "거래내역", "가게", "수단"})
    void doesNotConfirmAHeaderWithUnknownTitles(String title) {
        assertNotRecognized(sheet(sheetRow(1, title, "금액"), sheetRow(2, "2026-12-01", "100")));
        assertNotRecognized(sheet(sheetRow(1, "날짜", title), sheetRow(2, "2026-12-01", "100")));
        assertNotRecognized(sheet(sheetRow(1, "날짜", title, "입금"), sheetRow(2, "2026-12-01", "100", "")));
        assertNotRecognized(sheet(sheetRow(1, "날짜", "출금", title), sheetRow(2, "2026-12-01", "", "200")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"구분", "거래종류", "일자", "실결제금액", "금액(외화)", "거래일(예정)", "거래내역", "가게", "수단"})
    void doesNotTakeMemoOrPaymentMethodFromUnknownTitles(String title) {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", title),
                sheetRow(2, "2026-12-01", "100", "행복식당")));

        assertThat(result).extracting(UploadCandidate::memo, UploadCandidate::paymentMethod, UploadCandidate::type)
                .containsExactly(tuple(null, null, null));
    }

    // ---- 실제 사례 ----

    @Test
    void readsABankStatementWithZerosInTheOtherColumnWithoutAskingTheColumns() {
        // 실제 모델이 찾으신금액을 금액 열로, 거래종류를 유형 열로 답한 사례
        ai.columns(new ColumnsAnswer(1, "B", "D", "C", "F", "G", "TYPE_COLUMN", List.of("가상이체"), List.of(), null,
                null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "No", "거래일", "거래종류", "찾으신금액", "맡기신금액", "거래내용", "거래후잔액"),
                sheetRow(2, "1", "2026-12-01", "가상이체", "12,000", "0", "행복식당", "988,000"),
                sheetRow(3, "2", "2026-12-02", "가상이체", "0", "30,000", "가상급여", "1,018,000")));

        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::type,
                        UploadCandidate::memo, UploadCandidate::paymentMethod, UploadCandidate::errors)
                .containsExactly(tuple(DAY, 12000L, EXPENSE, "행복식당", null, List.of()),
                        tuple(DAY.plusDays(1), 30000L, INCOME, "가상급여", null, List.of()));
        assertThat(columnRequests()).isZero();
    }

    @Test
    void readsOnlyTheRowsBelowAHeaderUnderTitleRowsAndABlankRow() {
        // 3번 행은 빈 행이라 읽은 행에 없다
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "가상은행 거래내역조회"),
                sheetRow(2, "조회기간", "2026-12-01 ~ 2026-12-31"),
                sheetRow(4, "거래일시", "출금(원)", "입금(원)", "잔액(원)", "내용", "거래점"),
                sheetRow(5, "2026-12-01 09:10:11", "5,000", "0", "95,000", "달빛카페", "가상지점"),
                sheetRow(6, "2026-12-02 10:00:00", "0", "7,000", "102,000", "가상환급", "가상지점")));

        assertThat(result).extracting(UploadCandidate::rowNumber, UploadCandidate::ledgerDate,
                        UploadCandidate::amount, UploadCandidate::type, UploadCandidate::memo)
                .containsExactly(tuple(5, DAY, 5000L, EXPENSE, "달빛카페"),
                        tuple(6, DAY.plusDays(1), 7000L, INCOME, "가상환급"));
        assertThat(columnRequests()).isZero();
    }

    @Test
    void readsACardStatementWhenTheAnswerLeavesTheDateEmpty() {
        ai.columns(new ColumnsAnswer(1, null, "C", null, "B", null, "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "이용일", "가맹점명", "이용금액", "할부개월", "승인번호"),
                sheetRow(2, "2026-12-01", "행복식당", "12,000", "0", "12345678")));

        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::type,
                        UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple(DAY, 12000L, EXPENSE, "행복식당", null));
    }

    @Test
    void doesNotTakeTheInstallmentColumnAsThePaymentMethodOfACardStatement() {
        ai.columns(new ColumnsAnswer(1, "A", "C", null, "B", "D", "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "이용일", "가맹점명", "이용금액", "할부개월", "승인번호"),
                sheetRow(2, "2026-12-01", "행복식당", "12,000", "일시불", "12345678"),
                sheetRow(3, "2026-12-02", "달빛카페", "30,000", "3", "23456789")));

        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::memo,
                        UploadCandidate::paymentMethod)
                .containsExactly(tuple(DAY, 12000L, "행복식당", null),
                        tuple(DAY.plusDays(1), 30000L, "달빛카페", null));
    }

    @Test
    void doesNotTakeTheInstallmentColumnOfAnUnconfirmedHeaderBelowTitleRows() {
        ai.columns(new ColumnsAnswer(3, "A", "B", null, "C", "F", "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "가상은행 거래내역조회"),
                sheetRow(2, "조회기간", "2026-12-01 ~ 2026-12-31"),
                sheetRow(3, "일자", "실결제금액", "거래점", "예금주", "고객명(한글)", "할부개월"),
                sheetRow(4, "2026-12-01", "100", "행복식당", "김가상", "박가상", "일시불"),
                sheetRow(5, "2026-12-02", "200", "달빛카페", "이가상", "최가상", "3")));

        assertThat(result).extracting(UploadCandidate::rowNumber, UploadCandidate::ledgerDate,
                        UploadCandidate::amount, UploadCandidate::memo, UploadCandidate::paymentMethod,
                        UploadCandidate::errors)
                .containsExactly(tuple(4, DAY, 100L, "행복식당", null, List.of()),
                        tuple(5, DAY.plusDays(1), 200L, "달빛카페", null, List.of()));
    }

    // ---- 머리글 확정 ----

    @Test
    void readsSplitColumnsAndStillAsksTheCategoriesWithoutAskingTheColumns() {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "거래일자", "찾으신금액", "맡기신금액", "적요", "잔액"),
                sheetRow(2, "2026-12-01", "1,000", "", "행복식당", "9,000"),
                sheetRow(3, "2026-12-02", "", "2,000", "가상급여", "11,000")));

        assertThat(result).extracting(UploadCandidate::type, UploadCandidate::amount)
                .containsExactly(tuple(EXPENSE, 1000L), tuple(INCOME, 2000L));
        assertThat(ai.requests).extracting(request -> request.resultType().getSimpleName())
                .containsExactly("CategoryAnswer");
    }

    @Test
    void confirmsAHeaderInTheFifteenthRowReadAndKeepsFileRowNumbers() {
        List<SheetRow> rows = fillers(14);
        // 빈 행을 뺀 파일 행 번호라 머리글의 행 번호는 15보다 크다
        rows.add(sheetRow(40, "날짜", "금액"));
        rows.add(sheetRow(43, "2026-12-01", "100"));
        rows.add(sheetRow(47, "2026-12-02", "200"));

        List<UploadCandidate> result = candidates(new SpreadsheetContent(rows));

        assertThat(result).extracting(UploadCandidate::rowNumber, UploadCandidate::amount)
                .containsExactly(tuple(43, 100L), tuple(47, 200L));
    }

    @Test
    void doesNotConfirmAHeaderInTheSixteenthRowRead() {
        List<SheetRow> rows = fillers(15);
        rows.add(sheetRow(40, "날짜", "금액"));
        rows.add(sheetRow(43, "2026-12-01", "100"));

        assertNotRecognized(new SpreadsheetContent(rows));
    }

    @Test
    void takesTheFirstRowThatMatches() {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액"),
                sheetRow(2, "2026-12-01", "100"),
                sheetRow(3, "2026-12-02", "200"),
                sheetRow(4, "거래일", "이용금액")));

        assertThat(result).extracting(UploadCandidate::rowNumber).containsExactly(2, 3, 4);
    }

    @Test
    void doesNotConfirmAHeaderWithoutADateTitleOrWithTwo() {
        assertNotRecognized(sheet(sheetRow(1, "금액", "가맹점"), sheetRow(2, "100", "2026-12-01")));
        assertNotRecognized(sheet(sheetRow(1, "이용일", "승인일", "금액"),
                sheetRow(2, "2026-12-01", "2026-12-01", "100")));
    }

    @Test
    void doesNotConfirmAHeaderWithTwoAmountWithdrawalOrDepositTitles() {
        assertNotRecognized(sheet(sheetRow(1, "날짜", "금액", "이용금액"), sheetRow(2, "2026-12-01", "100", "100")));
        assertNotRecognized(sheet(sheetRow(1, "날짜", "출금", "출금액", "입금"),
                sheetRow(2, "2026-12-01", "100", "100", "")));
        assertNotRecognized(sheet(sheetRow(1, "날짜", "출금", "입금", "입금액"),
                sheetRow(2, "2026-12-01", "100", "", "")));
        assertNotRecognized(sheet(sheetRow(1, "날짜", "출금"), sheetRow(2, "2026-12-01", "100")));
        assertNotRecognized(sheet(sheetRow(1, "날짜", "입금"), sheetRow(2, "2026-12-01", "100")));
    }

    @Test
    void doesNotConfirmAHeaderWithAnAmountTitleBesideAWithdrawalOrDepositTitle() {
        assertNotRecognized(sheet(sheetRow(1, "날짜", "금액", "출금"), sheetRow(2, "2026-12-01", "100", "100")));
        assertNotRecognized(sheet(sheetRow(1, "날짜", "금액", "입금"), sheetRow(2, "2026-12-01", "100", "100")));
        assertNotRecognized(sheet(sheetRow(1, "날짜", "금액", "출금", "입금"),
                sheetRow(2, "2026-12-01", "100", "100", "")));
    }

    // ---- 같은 항목의 제목이 둘 ----

    @Test
    void doesNotDecideTheMemoWhenTwoColumnsHaveMemoTitles() {
        SpreadsheetContent content = sheet(
                sheetRow(1, "날짜", "출금", "입금", "내용", "적요"),
                sheetRow(2, "2026-12-01", "100", "", "행복식당", "달빛카페"));

        assertThat(candidates(content)).extracting(UploadCandidate::memo, UploadCandidate::type)
                .containsExactly(tuple(null, EXPENSE));
        assertThat(columnRequests()).isEqualTo(1);

        ai.columns(new ColumnsAnswer(1, "A", null, null, "E", null, "UNKNOWN", null, null, null, null, null));
        assertThat(candidates(content)).extracting(UploadCandidate::memo, UploadCandidate::type)
                .containsExactly(tuple("달빛카페", EXPENSE));
    }

    @Test
    void doesNotDecideThePaymentMethodWhenTwoColumnsHavePaymentTitles() {
        SpreadsheetContent content = sheet(
                sheetRow(1, "날짜", "금액", "결제수단", "카드명"),
                sheetRow(2, "2026-12-01", "100", "가상수단", "가상카드"));

        assertThat(candidates(content)).extracting(UploadCandidate::paymentMethod).containsExactly((String) null);

        ai.columns(new ColumnsAnswer(1, "A", "B", null, null, "D", "ALL_EXPENSE", null, null, null, null, null));
        assertThat(candidates(content)).extracting(UploadCandidate::paymentMethod).containsExactly("가상카드");
    }

    // ---- 열을 묻는 호출 ----

    @Test
    void asksTheColumnsForASingleAmountColumnEvenWhenTheMemoIsDecided() {
        candidates(sheet(sheetRow(1, "날짜", "금액", "적요"), sheetRow(2, "2026-12-01", "100", "")));

        assertThat(columnRequests()).isEqualTo(1);
    }

    @Test
    void leavesThePaymentMethodEmptyWhenTheColumnCallIsSkipped() {
        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "출금", "입금", "적요", "수단"),
                sheetRow(2, "2026-12-01", "100", "", "", "가상카드")));

        assertThat(result).extracting(UploadCandidate::paymentMethod).containsExactly((String) null);
        assertThat(ai.requests).isEmpty();
    }

    // ---- 도움 ----

    private long columnRequests() {
        return ai.requests.stream().filter(request -> request.resultType() == ColumnsAnswer.class).count();
    }

    private void assertNotRecognized(SpreadsheetContent content) {
        assertThat(extract(content)).isInstanceOf(Extraction.ColumnsNotRecognized.class);
    }

    private static List<SheetRow> fillers(int count) {
        List<SheetRow> rows = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            rows.add(sheetRow(i * 2, "가상 안내문"));
        }
        return rows;
    }
}
