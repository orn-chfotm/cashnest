package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.ReceiptContent;
import com.cashnest.upload.file.SpreadsheetContent;
import com.cashnest.upload.file.TextLine;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** AI가 없는 값을 JSON null 대신 글자 "null"로 답해도 빈 값으로 보는 규칙. */
class NullTextAnswerTest extends ExtractorTestSupport {

    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3};

    // ---- 다른 양식의 열 답 ----

    @Test
    void readsABankStatementAnsweredWithNullTextColumns() {
        ai.columns(new ColumnsAnswer(1, "A", "C", "null", "B", "null", "WITHDRAWAL_DEPOSIT", null, null, "C", "D",
                null));

        List<UploadCandidate> result = candidates(bankSheet());

        assertThat(result).extracting(UploadCandidate::ledgerDate, UploadCandidate::amount, UploadCandidate::type,
                        UploadCandidate::memo, UploadCandidate::paymentMethod, UploadCandidate::errors)
                .containsExactly(
                        tuple(LocalDate.of(2026, 12, 1), 1000L, EXPENSE, "행복식당", null, List.of()),
                        tuple(LocalDate.of(2026, 12, 2), 2000L, INCOME, "급여", null, List.of()));
    }

    @ParameterizedTest(name = "{0}Column=''{1}''")
    @CsvSource(ignoreLeadingAndTrailingWhitespace = false, value = {
            "amount,null", "amount,NULL", "amount, Null ",
            "type,null", "type,NULL", "type, Null ",
            "memo,null", "memo,NULL", "memo, Null ",
            "paymentMethod,null", "paymentMethod,NULL", "paymentMethod, Null ",
            "withdrawal,null", "withdrawal,NULL", "withdrawal, Null ",
            "deposit,null", "deposit,NULL", "deposit, Null "})
    void unusedOrOptionalColumnAnsweredAsNullTextEqualsJsonNull(String slot, String nullText) {
        ai.columns(answerWith(slot, null));
        List<UploadCandidate> expected = candidates(bankSheet());

        ai.columns(answerWith(slot, nullText));

        assertThat(expected).hasSize(2);
        assertThat(candidates(bankSheet())).isEqualTo(expected);
    }

    @ParameterizedTest(name = "{0}: 날짜={1}, 금액={2}, 출금={3}, 입금={4}")
    @CsvSource({
            "ALL_EXPENSE, null, C, C, D",
            "ALL_EXPENSE, A, null, C, D",
            "WITHDRAWAL_DEPOSIT, null, C, C, D",
            "WITHDRAWAL_DEPOSIT, A, C, null, D",
            "WITHDRAWAL_DEPOSIT, A, C, C, null"})
    void requiredColumnAnsweredAsNullTextIsNotRecognized(String typeRule, String date, String amount,
                                                         String withdrawal, String deposit) {
        // CsvSource는 따옴표 없는 null도 글자로 넘긴다
        ai.columns(new ColumnsAnswer(1, date, amount, null, "B", null, typeRule, null, null, withdrawal, deposit,
                null));

        assertThat(extract(bankSheet())).isInstanceOf(Extraction.ColumnsNotRecognized.class);
    }

    @Test
    void nullTextWrittenInTheFileIsKept() {
        ai.columns(new ColumnsAnswer(1, "A", "B", null, "C", "D", "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> result = candidates(sheet(
                sheetRow(1, "날짜", "금액", "가게", "수단"),
                sheetRow(2, "2026-12-01", "100", "null", "NULL")));

        assertThat(result).extracting(UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple("null", "NULL"));
    }

    // ---- 영수증과 텍스트의 답 ----

    @ParameterizedTest
    @ValueSource(strings = {"null", "NULL", " Null "})
    void receiptMemoAndPaymentMethodAnsweredAsNullTextAreEmpty(String nullText) {
        ai.receipt(new ReceiptAnswer("2026-12-01", "1000", "EXPENSE", null, nullText, nullText));

        assertThat(candidates(new ReceiptContent(JPEG))).containsExactly(new UploadCandidate(1, EXPENSE,
                LocalDate.of(2026, 12, 1), 1000L, null, false, null, null, List.of(), null));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "NULL", " Null "})
    void textMemoAndPaymentMethodAnsweredAsNullTextAreEmpty(String nullText) {
        ai.text(request -> new TextAnswer(List.of(
                new TextAnswer.Line(1, true, "2026-12-01", "1000", "EXPENSE", null, nullText, nullText))));

        assertThat(candidates(textLines(1))).containsExactly(new UploadCandidate(1, EXPENSE,
                LocalDate.of(2026, 12, 1), 1000L, null, false, null, null, List.of(), null));
    }

    @Test
    void valuesContainingNullOnlyInPartAreKept() {
        ai.receipt(new ReceiptAnswer("2026-12-01", "1000", null, null, "null 상점", "null카드"));
        ai.text(request -> new TextAnswer(List.of(
                new TextAnswer.Line(1, true, "2026-12-01", "1000", null, null, "null 상점", "null카드"))));

        assertThat(candidates(new ReceiptContent(JPEG)))
                .extracting(UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple("null 상점", "null카드"));
        assertThat(candidates(textLines(1)))
                .extracting(UploadCandidate::memo, UploadCandidate::paymentMethod)
                .containsExactly(tuple("null 상점", "null카드"));
    }

    @Test
    void unansweredLineKeepsItsOriginalNullTextAsMemo() {
        ai.text(request -> new TextAnswer(List.of()));

        assertThat(candidates(text(new TextLine(1, "null"))))
                .extracting(UploadCandidate::memo)
                .containsExactly("null");
    }

    // ---- 도움 ----

    private static SpreadsheetContent bankSheet() {
        return sheet(sheetRow(1, "일자", "내역", "나간돈", "들어온돈"),
                sheetRow(2, "2026-12-01", "행복식당", "1,000", ""),
                sheetRow(3, "2026-12-02", "급여", "", "2000"));
    }

    /**
     * {@code slot} 열만 {@code value}로 답한다. 출금·입금 열은 쓰지 않는 기준(ALL_EXPENSE)에서, 나머지는
     * 출금·입금 기준에서 확인한다.
     */
    private static ColumnsAnswer answerWith(String slot, String value) {
        boolean unusedSplit = slot.equals("withdrawal") || slot.equals("deposit");
        return new ColumnsAnswer(1, "A", slot.equals("amount") ? value : "C", slot.equals("type") ? value : null,
                slot.equals("memo") ? value : "B", slot.equals("paymentMethod") ? value : null,
                unusedSplit ? "ALL_EXPENSE" : "WITHDRAWAL_DEPOSIT", null, null,
                slot.equals("withdrawal") ? value : "C", slot.equals("deposit") ? value : "D", null);
    }
}
