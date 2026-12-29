package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cashnest.ai.client.AiCallException;
import com.cashnest.ai.client.AiFailureType;
import com.cashnest.ai.code.AiExceptionCode;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.ReceiptContent;
import com.cashnest.upload.file.SheetRow;
import com.cashnest.upload.file.SpreadsheetContent;
import com.cashnest.upload.file.TextLine;
import com.cashnest.upload.file.UploadContent;
import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** 호출 순서, 중단, 실패, 로그, 규모. */
@ExtendWith(OutputCaptureExtension.class)
class CandidateExtractorFlowTest extends ExtractorTestSupport {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @AfterEach
    void stopStatistics() {
        statistics().setStatisticsEnabled(false);
    }

    // ---- 중단 ----

    /** 호출 {@code allowed}번까지 진행 중이고 그다음 확인부터 아니다. */
    @ParameterizedTest
    @CsvSource({"RECEIPT, 0", "TEXT, 0", "TEXT, 1", "SPREADSHEET, 0", "SPREADSHEET, 1"})
    void stopsBeforeTheNextCallWhenInactive(String kind, int allowed) {
        answerColumns();
        AtomicInteger checks = new AtomicInteger();

        Extraction result = extractor.extract(userId, content(kind), () -> checks.getAndIncrement() < allowed);

        assertThat(result).isInstanceOf(Extraction.Stopped.class);
        assertThat(ai.requests).hasSize(allowed);
    }

    // ---- 실패 ----

    @ParameterizedTest
    @CsvSource({
            "RECEIPT, 1, TIMEOUT", "TEXT, 1, INVALID_FORMAT", "TEXT, 2, PROVIDER_ERROR",
            "SPREADSHEET, 1, TRUNCATED", "SPREADSHEET, 2, TIMEOUT"})
    void anyFailedCallFailsTheWholeExtraction(String kind, int failingCall, AiFailureType failure) {
        failAt(failingCall, new AiCallException(failure));

        assertThatThrownBy(() -> extract(content(kind)))
                .isInstanceOfSatisfying(ApplicationException.class,
                        e -> assertThat(e.getExceptionCode()).isEqualTo(AiExceptionCode.AI_UNAVAILABLE));
        assertThat(ai.requests).hasSize(failingCall);
    }

    @ParameterizedTest
    @CsvSource({"RECEIPT, 1", "TEXT, 2", "SPREADSHEET, 2"})
    void otherExceptionsAreThrownAsTheyAre(String kind, int failingCall) {
        IllegalStateException failure = new IllegalStateException("boom");
        failAt(failingCall, failure);

        assertThatThrownBy(() -> extract(content(kind))).isSameAs(failure);
    }

    // ---- 텍스트 40줄(4번) ----

    @Test
    void aFailedThirdTextCallFailsTheWholeExtractionWithoutTheFourthCall() {
        failAt(3, new AiCallException(AiFailureType.TIMEOUT));

        assertThatThrownBy(() -> extract(textLines(40)))
                .isInstanceOfSatisfying(ApplicationException.class,
                        e -> assertThat(e.getExceptionCode()).isEqualTo(AiExceptionCode.AI_UNAVAILABLE));
        assertThat(ai.requests).hasSize(3);
    }

    @ParameterizedTest
    @CsvSource({"2", "3"})
    void stopsBetweenTextCallsWhenInactive(int allowed) {
        AtomicInteger checks = new AtomicInteger();

        Extraction result = extractor.extract(userId, textLines(40), () -> checks.getAndIncrement() < allowed);

        assertThat(result).isInstanceOf(Extraction.Stopped.class);
        assertThat(ai.requests).hasSize(allowed);
    }

    // ---- 실행기와 로그 ----

    @Test
    void everyCallGoesThroughTheReservedExecutorWithoutCountingUsage(CapturedOutput output) {
        answerColumns();

        extract(content("TEXT"));
        extract(content("SPREADSHEET"));

        assertThat(ai.transactionActive).containsExactly(false, false, false, false);
        assertThat(output.getAll().lines().filter(line -> line.contains("ai call feature=UPLOAD_SCAN result=SUCCESS")))
                .hasSize(4);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ai_usages WHERE user_id = ?", Integer.class, userId))
                .isZero();
    }

    @Test
    void fileContentMemoAndAnswersAreNotLogged(CapturedOutput output) {
        ai.text(request -> new TextAnswer(List.of(new TextAnswer.Line(1, true, "DATE-SECRET-11aa",
                "AMOUNT-SECRET-22bb", null, "CATEGORY-SECRET", "MEMO-SECRET-33cc", null))));
        ai.columns(new ColumnsAnswer(1, "A", "B", null, "C", null, "ALL_EXPENSE", null, null, null, null, null));

        List<UploadCandidate> fromText = candidates(text(new TextLine(1, "LINE-SECRET-44dd")));
        candidates(sheet(sheetRow(1, "날짜", "금액", "HEADER-SECRET-55ee"),
                sheetRow(2, "2026-12-01", "100", "STORE-SECRET-66ff")));

        assertThat(fromText).extracting(UploadCandidate::memo).containsExactly("MEMO-SECRET-33cc");
        assertThat(output.getAll()).contains("ai call ").doesNotContain("LINE-SECRET", "DATE-SECRET",
                "AMOUNT-SECRET", "CATEGORY-SECRET", "MEMO-SECRET", "HEADER-SECRET", "STORE-SECRET");
    }

    // ---- 규모 ----

    @Test
    void readsThousandRowsWithoutQueryingPerRow() {
        answerColumns();
        Statistics statistics = statistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        candidates(rows(2));
        long queriesForFew = statistics.getPrepareStatementCount();
        statistics.clear();
        List<UploadCandidate> many = candidates(rows(1000));
        long queriesForMany = statistics.getPrepareStatementCount();

        assertThat(many).hasSize(1000);
        assertThat(many.get(0).rowNumber()).isEqualTo(2);
        assertThat(many.get(999).rowNumber()).isEqualTo(1001);
        assertThat(ai.requests).hasSize(4);
        assertThat(queriesForMany).isEqualTo(queriesForFew).isBetween(1L, 2L);
    }

    // ---- 도움 ----

    private Statistics statistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    /** 사진은 1번, 텍스트(11줄)와 다른 양식은 2번 부른다. */
    private static UploadContent content(String kind) {
        return switch (kind) {
            case "RECEIPT" -> new ReceiptContent(new byte[]{1});
            case "TEXT" -> textLines(11);
            default -> rows(2);
        };
    }

    private static SpreadsheetContent rows(int count) {
        List<SheetRow> rows = new ArrayList<>(List.of(sheetRow(1, "날짜", "금액", "가게")));
        for (int i = 1; i <= count; i++) {
            rows.add(sheetRow(i + 1, "2026-12-01", "100", "가상상점"));
        }
        return new SpreadsheetContent(rows);
    }

    private void answerColumns() {
        ai.columns(new ColumnsAnswer(1, "A", "B", null, "C", null, "ALL_EXPENSE", null, null, null, null, null));
    }

    /** {@code call}번째 호출에서 예외를 던지고 그 앞의 호출은 정상으로 답한다. */
    private void failAt(int call, RuntimeException failure) {
        answerColumns();
        ai.failAt(call, failure);
    }
}
