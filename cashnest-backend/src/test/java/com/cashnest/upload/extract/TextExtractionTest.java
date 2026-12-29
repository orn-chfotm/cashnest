package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.TextContent;
import com.cashnest.upload.file.TextLine;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/** 텍스트 파일의 추출. */
class TextExtractionTest extends ExtractorTestSupport {

    // ---- 보내는 것 ----

    @ParameterizedTest
    @CsvSource({"1, 1, 1", "10, 1, 10", "11, 2, 1", "20, 2, 10", "21, 3, 1", "40, 4, 10"})
    void sendsTenLinesPerCall(int lineCount, int calls, int lastCallSize) {
        candidates(textLines(lineCount));

        assertThat(ai.requests).hasSize(calls);
        assertThat(ai.requests).allSatisfy(request -> assertThat(sentNumbers(request)).hasSizeLessThanOrEqualTo(10));
        assertThat(sentNumbers(ai.requests.get(calls - 1))).hasSize(lastCallSize);
        assertThat(ai.requests.stream().flatMap(request -> sentNumbers(request).stream()).toList())
                .isEqualTo(IntStream.rangeClosed(1, lineCount).boxed().toList());
        assertThat(ai.transactionActive).hasSize(calls).containsOnly(false);
    }

    @Test
    void sendsFileLineNumbersTextAndMyCategoryNamesOnly() throws Exception {
        long categoryId = addCategoryWithRecognizableId(userId, EXPENSE, "내전용지출");
        long otherId = signupAndGetId(uniqueEmail());
        addCategory(otherId, EXPENSE, "남의카테고리", 500);

        candidates(text(new TextLine(2, "12/1 사과 3,000원"), new TextLine(5, "우유 2500")));

        assertThat(ai.requests).hasSize(1);
        AiRequest<?> request = ai.requests.get(0);
        assertThat(request.feature()).isEqualTo(AiFeature.UPLOAD_SCAN);
        assertThat(request.resultType()).isEqualTo(TextAnswer.class);
        assertThat(request.images()).isEmpty();
        // 연도가 없는 날짜를 짐작하지 않게 지시하고 오늘 날짜를 보내지 않는다
        assertThat(request.systemPrompt()).containsPattern("[가-힣]").contains("지시", "연도")
                .doesNotContain("사과", "우유 2500");
        assertThat(request.systemPrompt() + request.userText())
                .doesNotContain(email, String.valueOf(categoryId), "남의카테고리", LocalDate.now().toString());
        JsonNode body = body(request);
        assertThat(body.propertyNames()).containsExactlyInAnyOrder("categories", "lines");
        assertThat(strings(body.get("categories").get("EXPENSE"))).contains("식비", "내전용지출");
        assertThat(body.get("categories").propertyNames()).containsExactlyInAnyOrder("EXPENSE", "INCOME");
        assertThat(body.get("lines").size()).isEqualTo(2);
        for (JsonNode line : body.get("lines")) {
            assertThat(line.propertyNames()).containsExactlyInAnyOrder("line", "text");
        }
        assertThat(sentNumbers(request)).containsExactly(2, 5);
        assertThat(body.get("lines").get(0).get("text").asString()).isEqualTo("12/1 사과 3,000원");
        assertThat(numericProperties(body)).containsOnly("line");
    }

    // ---- 받는 것 ----

    @Test
    void attachesAnswersOfEveryCallToTheOriginalLineNumbers() {
        // 빈 줄이 빠져 번호가 2, 4, 6 ... 으로 건너뛰는 21줄
        TextContent content = new TextContent(IntStream.rangeClosed(1, 21)
                .mapToObj(i -> new TextLine(i * 2, "가상 구매 " + i)).toList());
        ai.text(answerEach(number -> transaction(number, "2026-12-01", "1000", "답 " + number)));

        List<UploadCandidate> result = candidates(content);

        assertThat(ai.requests).hasSize(3);
        List<Integer> numbers = IntStream.rangeClosed(1, 21).map(i -> i * 2).boxed().toList();
        assertThat(ai.requests.stream().flatMap(request -> sentNumbers(request).stream()).toList())
                .isEqualTo(numbers);
        assertThat(result).extracting(UploadCandidate::rowNumber).containsExactlyElementsOf(numbers);
        assertThat(result).allSatisfy(c -> assertThat(c.memo()).isEqualTo("답 " + c.rowNumber()));
    }

    @Test
    void makesCandidatesFromTransactionLinesOnlyInLineOrder() {
        long food = addCategory(userId, EXPENSE, "장보기", 500);
        long bonus = addCategory(userId, INCOME, "용돈표식", 500);
        ai.text(request -> new TextAnswer(List.of(
                new TextAnswer.Line(7, true, "2026-12-03", "50000", "INCOME", "용돈표식", "용돈", null),
                new TextAnswer.Line(2, false, null, null, null, null, "제목", null),
                new TextAnswer.Line(3, true, "2026.12.01", "3,000원", "EXPENSE", "장보기", "사과", "현금"))));

        List<UploadCandidate> result = candidates(text(new TextLine(2, "12월 장보기 목록"),
                new TextLine(3, "2026.12.01 사과 3,000원 현금"), new TextLine(7, "2026-12-03 용돈 50000")));

        assertThat(result).containsExactly(
                new UploadCandidate(3, EXPENSE, LocalDate.of(2026, 12, 1), 3000L, food, true, "사과", "현금", List.of(),
                        null),
                new UploadCandidate(7, INCOME, LocalDate.of(2026, 12, 3), 50000L, bonus, true, "용돈", null, List.of(),
                        null));
    }

    @Test
    void hasNoCandidateWhenNoLineIsATransaction() {
        ai.text(answerEach(number -> notTransaction(number)));

        List<UploadCandidate> result = candidates(textLines(21));

        assertThat(ai.requests).hasSize(3);
        assertThat(result).isEmpty();
    }

    @Test
    void unansweredLineBecomesAnErrorRowWithTheOriginalTextAsMemo() {
        ai.text(request -> new TextAnswer(List.of(notTransaction(1))));

        assertThat(candidates(text(new TextLine(1, "제목"), new TextLine(4, "2026-12-01 사과 3000"))))
                .containsExactly(errorRow(4, "2026-12-01 사과 3000"));
    }

    @Test
    void originalTextOfAnErrorRowIsCutTo200() {
        ai.text(request -> new TextAnswer(List.of()));

        assertThat(candidates(text(new TextLine(1, "가".repeat(200) + "나"))))
                .containsExactly(errorRow(1, "가".repeat(200)));
    }

    @Test
    void lineAnsweredTwiceOrWithoutATransactionFlagIsNotTrusted() {
        ai.text(request -> new TextAnswer(List.of(
                transaction(1, "2026-12-01", "1000", "첫 답"),
                notTransaction(1),
                transaction(2, "2026-12-01", "2000", "두 번"),
                transaction(2, "2026-12-01", "2000", "두 번"),
                new TextAnswer.Line(3, null, "2026-12-01", "3000", null, null, "모름", null),
                transaction(4, "2026-12-01", "4000", "한 번"))));

        List<UploadCandidate> result = candidates(textLines(4));

        assertThat(result).containsExactly(errorRow(1, "가상 구매 1"), errorRow(2, "가상 구매 2"),
                errorRow(3, "가상 구매 3"), new UploadCandidate(4, null, LocalDate.of(2026, 12, 1), 4000L, null, false,
                        "한 번", null, List.of(), null));
    }

    @Test
    void numbersThatWereNotSentAreIgnored() {
        ai.text(request -> new TextAnswer(List.of(transaction(1, "2026-12-01", "1000", "보낸 줄"),
                transaction(99, "2026-12-01", "1000", "없는 줄"), transaction(0, "2026-12-01", "1000", "0번"),
                transaction(-1, "2026-12-01", "1000", "음수"), transaction(null, "2026-12-01", "1000", "번호 없음"))));

        assertThat(candidates(textLines(1))).extracting(UploadCandidate::rowNumber, UploadCandidate::memo)
                .containsExactly(org.assertj.core.api.Assertions.tuple(1, "보낸 줄"));
    }

    @Test
    void numbersOfTheFirstCallAreIgnoredInTheSecondCall() {
        ai.text(request -> {
            List<TextAnswer.Line> lines = new ArrayList<>(sentNumbers(request).stream()
                    .map(number -> transaction(number, "2026-12-01", "1000", "제때")).toList());
            if (sentNumbers(request).contains(11)) {
                lines.add(transaction(1, "2026-12-01", "9000", "늦은 답"));
                lines.add(notTransaction(2));
            }
            return new TextAnswer(lines);
        });

        List<UploadCandidate> result = candidates(textLines(11));

        assertThat(result).hasSize(11).allMatch(c -> c.memo().equals("제때") && c.errors().isEmpty());
    }

    @Test
    void nullListAndNullElementAreTreatedAsNoAnswer() {
        ai.text(request -> new TextAnswer(null));

        assertThat(candidates(textLines(1))).containsExactly(errorRow(1, "가상 구매 1"));

        ai.text(request -> new TextAnswer(Arrays.asList(null, notTransaction(1), null)));

        assertThat(candidates(textLines(2))).containsExactly(errorRow(2, "가상 구매 2"));
    }

    @Test
    void checksDateAndAmountAgain() {
        ai.text(request -> new TextAnswer(List.of(
                transaction(1, "12/1", "삼천", "읽지 못함"),
                transaction(2, "2100-01-01", "10000000001", "범위 밖"),
                transaction(3, null, "  ", "값 없음"),
                transaction(4, "1999-12-31", "0", "하한"))));

        List<UploadCandidate> result = candidates(textLines(4));

        assertThat(row(result, 1).ledgerDate()).isNull();
        assertThat(row(result, 1).amount()).isNull();
        assertThat(row(result, 1).errors()).containsExactlyInAnyOrder(
                error("ledgerDate", "'12/1'은 날짜로 읽을 수 없습니다."),
                error("amount", "'삼천'은 금액으로 읽을 수 없습니다."));
        assertThat(row(result, 2).ledgerDate()).isEqualTo(LocalDate.of(2100, 1, 1));
        assertThat(row(result, 2).amount()).isEqualTo(10_000_000_001L);
        assertThat(row(result, 2).errors()).containsExactlyInAnyOrder(error("ledgerDate", DATE_RANGE),
                error("amount", AMOUNT_TOO_LARGE));
        assertThat(row(result, 3).errors()).containsExactlyInAnyOrder(error("ledgerDate", NO_DATE),
                error("amount", NO_AMOUNT));
        assertThat(row(result, 4).amount()).isZero();
        assertThat(row(result, 4).errors()).containsExactlyInAnyOrder(error("ledgerDate", DATE_RANGE),
                error("amount", AMOUNT_TOO_SMALL));
    }

    @Test
    void unknownTypeIsNullAndLongValuesAreCutWithoutAnError() {
        ai.text(request -> new TextAnswer(List.of(new TextAnswer.Line(1, true, "2026-12-01", "1000", "OTHER", "식비",
                "가".repeat(201), "다".repeat(31)))));

        assertThat(candidates(textLines(1))).containsExactly(new UploadCandidate(1, null, LocalDate.of(2026, 12, 1),
                1000L, null, false, "가".repeat(200), "다".repeat(30), List.of(), null));
    }

    // ---- 도움 ----

    private static List<Integer> sentNumbers(AiRequest<?> request) {
        List<Integer> numbers = new ArrayList<>();
        body(request).path("lines").forEach(line -> numbers.add(line.get("line").asInt()));
        return numbers;
    }

    private static Function<AiRequest<?>, TextAnswer> answerEach(Function<Integer, TextAnswer.Line> line) {
        return request -> new TextAnswer(sentNumbers(request).stream().map(line).toList());
    }

    private static TextAnswer.Line transaction(Integer number, String date, String amount, String memo) {
        return new TextAnswer.Line(number, true, date, amount, null, null, memo, null);
    }

    private static TextAnswer.Line notTransaction(Integer number) {
        return new TextAnswer.Line(number, false, null, null, null, null, null, null);
    }

    private static UploadCandidate errorRow(int rowNumber, String memo) {
        return new UploadCandidate(rowNumber, null, null, null, null, false, memo, null,
                List.of(error("ledgerDate", NO_DATE), error("amount", NO_AMOUNT)), null);
    }
}
