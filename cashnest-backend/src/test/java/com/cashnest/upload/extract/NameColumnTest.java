package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.SpreadsheetContent;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * 머리글 행에 이름을 나타내는 제목이 있는 열(이름 열)은 AI가 어떤 항목으로 답해도 쓰지 않는다. {@code 거래일, 금액}은 BE가
 * 머리글을 확정하고, {@code 일자, 실결제금액}은 확정하지 못해 AI의 답을 쓴다. 모든 값은 가상이다.
 */
class NameColumnTest extends ExtractorTestSupport {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 1);

    // ---- 메모와 결제수단 ----

    @ParameterizedTest
    @CsvSource({"거래일,금액", "일자,실결제금액"})
    void doesNotUseTheNameColumnAsMemoAndAsksNoCategories(String date, String amount) {
        ai.columns(memoAndPayment("C", null));

        List<UploadCandidate> result = candidates(named(date, amount, "예금주"));

        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::type,
                        UploadCandidate::memo, UploadCandidate::errors)
                .containsExactly(tuple(DAY, 100L, EXPENSE, null, List.of()),
                        tuple(DAY.plusDays(1), 200L, EXPENSE, null, List.of()));
        assertThat(ai.requests).extracting(request -> request.resultType().getSimpleName())
                .containsExactly("ColumnsAnswer");
    }

    @ParameterizedTest
    @CsvSource({"거래일,금액", "일자,실결제금액"})
    void doesNotUseTheNameColumnAsPaymentMethod(String date, String amount) {
        ai.columns(memoAndPayment(null, "C"));

        List<UploadCandidate> result = candidates(named(date, amount, "예금주"));

        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::type,
                        UploadCandidate::paymentMethod, UploadCandidate::errors)
                .containsExactly(tuple(DAY, 100L, EXPENSE, null, List.of()),
                        tuple(DAY.plusDays(1), 200L, EXPENSE, null, List.of()));
    }

    // ---- 이름 제목 ----

    @ParameterizedTest
    @ValueSource(strings = {"성명", "성 명", " 예금주 ", "고객명(한글)", "이름", "회원명"})
    void recognizesNameTitles(String title) {
        ai.columns(memoAndPayment("C", "C"));

        List<UploadCandidate> result = candidates(named("거래일", "금액", title));

        assertThat(result).extracting(UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple(null, null), tuple(null, null));
    }

    @ParameterizedTest
    @CsvSource({
            "거래일, 금액, 가맹점 이름", "일자, 실결제금액, 가맹점 이름",
            "거래일, 금액, 성명(부서)", "거래일, 금액, 받는분", "거래일, 금액, 예금주(원)"})
    void usesColumnsWhoseTitlesAreNotNameTitles(String date, String amount, String title) {
        ai.columns(memoAndPayment("C", null));

        List<UploadCandidate> result = candidates(named(date, amount, title));

        assertThat(result).extracting(UploadCandidate::memo).containsExactly("김가상", "박가상 1234");
    }

    @Test
    void excludesTheNameColumnWhenTheHeaderHasOnlyTwoValues() {
        ai.columns(memoAndPayment("C", "C"));

        // 금액 열에 제목이 없어 머리글 행에 값이 있는 칸이 둘뿐이다
        List<UploadCandidate> result = candidates(named("일자", "", "예금주"));

        assertThat(result).extracting(UploadCandidate::amount, UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple(100L, null, null), tuple(200L, null, null));
    }

    @Test
    void ignoresNameTitlesOutsideTheHeaderRow() {
        ai.columns(new ColumnsAnswer(2, "A", "B", null, "C", null, "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "가상 조회", "", "예금주"),
                sheetRow(2, "거래일", "금액", "거래점"),
                sheetRow(3, "2026-12-01", "100", "행복식당")));

        assertThat(result).extracting(UploadCandidate::memo).containsExactly("행복식당");
    }

    @Test
    void excludesEveryNameColumnOfAnUnconfirmedHeaderBelowTitleRows() {
        // 머리글은 3행이고 D, E가 모두 이름 열이다
        ai.columns(new ColumnsAnswer(3, "A", "B", null, "D", "E", "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "가상은행 거래내역조회"),
                sheetRow(2, "조회기간", "2026-12-01 ~ 2026-12-31"),
                sheetRow(3, "일자", "실결제금액", "거래점", "예금주", "고객명(한글)", "할부개월"),
                sheetRow(4, "2026-12-01", "100", "행복식당", "김가상", "박가상", "일시불"),
                sheetRow(5, "2026-12-02", "200", "달빛카페", "이가상", "최가상", "3")));

        assertThat(result).extracting(UploadCandidate::rowNumber, UploadCandidate::ledgerDate,
                        UploadCandidate::amount, UploadCandidate::memo, UploadCandidate::paymentMethod,
                        UploadCandidate::errors)
                .containsExactly(tuple(4, DAY, 100L, null, null, List.of()),
                        tuple(5, DAY.plusDays(1), 200L, null, null, List.of()));
        assertThat(ai.requests).extracting(request -> request.resultType().getSimpleName())
                .containsExactly("ColumnsAnswer");
    }

    // ---- BE가 정한 열 ----

    @Test
    void keepsTheColumnsDecidedByTitlesWhenTheAnswerChoosesTheNameColumn() {
        ai.columns(memoAndPayment("E", "E"));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "거래일", "금액", "적요", "카드명", "예금주"),
                sheetRow(2, "2026-12-01", "100", "행복식당", "가상카드", "김가상")));

        assertThat(result).extracting(UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple("행복식당", "가상카드"));
    }

    // ---- 다른 항목의 답 ----

    @ParameterizedTest
    @CsvSource({"거래일,금액", "일자,실결제금액"})
    void doesNotUseTheNameColumnAsTypeColumn(String date, String amount) {
        ai.columns(new ColumnsAnswer(1, "A", "B", "C", null, null, "TYPE_COLUMN", List.of("김가상"),
                List.of("박가상 1234"), null, null, null));

        List<UploadCandidate> result = candidates(named(date, amount, "예금주"));

        assertThat(result).extracting(UploadCandidate::amount, UploadCandidate::type)
                .containsExactly(tuple(100L, null), tuple(200L, null));
    }

    @Test
    void readsTheDateTitleColumnWhenTheAnswerChoosesTheNameColumnAsDate() {
        ai.columns(new ColumnsAnswer(1, "C", "B", null, null, null, "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "실결제금액", "예금주"),
                sheetRow(2, "2026-12-01", "100", "2026-11-11")));

        assertThat(result).extracting(UploadCandidate::ledgerDate).containsExactly(DAY);
    }

    @Test
    void doesNotReadTheAmountFromTheNameColumn() {
        ai.columns(new ColumnsAnswer(1, "A", "C", null, null, null, "ALL_EXPENSE", null, null, null, null, null));

        Extraction extraction = extract(sheet(
                sheetRow(1, "일자", "실결제금액", "예금주"),
                sheetRow(2, "2026-12-01", "100", "777")));

        assertThat(extraction).isInstanceOf(Extraction.ColumnsNotRecognized.class);
    }

    @ParameterizedTest
    @CsvSource({"C,D", "D,C"})
    void doesNotReadWithdrawalsOrDepositsFromTheNameColumn(String withdrawal, String deposit) {
        ai.columns(new ColumnsAnswer(1, "A", null, null, null, null, "WITHDRAWAL_DEPOSIT", null, null, withdrawal,
                deposit, null));

        Extraction extraction = extract(sheet(
                sheetRow(1, "일자", "실결제금액", "예금주", "거래점"),
                sheetRow(2, "2026-12-01", "100", "777", "888")));

        assertThat(extraction).isInstanceOf(Extraction.ColumnsNotRecognized.class);
    }

    // ---- 도움 ----

    /** 머리글 행이 1번이고 날짜 A, 금액 B, 모두 지출인 답. */
    private static ColumnsAnswer memoAndPayment(String memo, String paymentMethod) {
        return new ColumnsAnswer(1, "A", "B", null, memo, paymentMethod, "ALL_EXPENSE", null, null, null, null, null);
    }

    /** C열의 아래 값에 숫자가 섞인 이름이 있는 표. */
    private static SpreadsheetContent named(String date, String amount, String title) {
        return sheet(
                sheetRow(1, date, amount, title),
                sheetRow(2, "2026-12-01", "100", "김가상"),
                sheetRow(3, "2026-12-02", "200", "박가상 1234"));
    }
}
