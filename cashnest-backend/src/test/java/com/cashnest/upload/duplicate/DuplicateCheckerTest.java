package com.cashnest.upload.duplicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertTimeout;

import com.cashnest.ai.client.AiCallException;
import com.cashnest.ai.client.AiClient;
import com.cashnest.ai.client.AiFailureType;
import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.category.domain.CategoryType;
import com.cashnest.global.error.code.SystemExceptionCode;
import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.support.ApiTestSupport;
import com.cashnest.upload.domain.CandidateDuplicate;
import com.cashnest.upload.domain.CandidateError;
import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.DuplicateMatch;
import com.cashnest.upload.domain.DuplicateSource;
import com.cashnest.upload.domain.DuplicateStatus;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.service.UploadResult;
import jakarta.persistence.EntityManagerFactory;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.IntStream;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 비슷한 거래를 추리고 AI에 묻는 동작. 실제 DB와 AI 대역을 쓴다. AI에 보내는 {@code userText}는
 * {@code {"pairs":[{"pair":번호,"row":{...},"other":{...}}]}} 형식의 JSON이며, row는 표시를 붙일 후보,
 * other는 비교 상대다. 두 쪽의 필드는 date, type, amount, memo, category, paymentMethod다.
 */
@Import(DuplicateCheckerTest.FakeAiConfig.class)
@ExtendWith(OutputCaptureExtension.class)
class DuplicateCheckerTest extends ApiTestSupport {

    private static final CategoryType EXPENSE = CategoryType.EXPENSE;
    private static final CategoryType INCOME = CategoryType.INCOME;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private DuplicateChecker checker;

    @Autowired
    private FakeAiClient ai;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private String email;
    private long userId;

    @BeforeEach
    void setUpMember() throws Exception {
        ai.reset();
        email = uniqueEmail();
        userId = signupAndGetId(email);
    }

    @AfterEach
    void stopStatistics() {
        statistics().setStatisticsEnabled(false);
    }

    // ---- 비교 대상 ----

    @Test
    void dateDifferenceOfZeroAndOneDayIsSimilarButTwoDaysIsNot() {
        ledger("2026-12-10", EXPENSE, 1000, "L0");
        ledger("2026-12-09", EXPENSE, 2000, "L-1");
        ledger("2026-12-11", EXPENSE, 3000, "L+1");
        ledger("2026-12-08", EXPENSE, 4000, "L-2");
        ledger("2026-12-12", EXPENSE, 5000, "L+2");

        UploadResult.Completed result = unchecked(
                candidate(1, "2026-12-10", 1000, "C1"), candidate(2, "2026-12-10", 2000, "C2"),
                candidate(3, "2026-12-10", 3000, "C3"), candidate(4, "2026-12-10", 4000, "C4"),
                candidate(5, "2026-12-10", 5000, "C5"));

        assertMatches(result, 1, DuplicateStatus.UNCHECKED, 1, "L0");
        assertMatches(result, 2, DuplicateStatus.UNCHECKED, 1, "L-1");
        assertMatches(result, 3, DuplicateStatus.UNCHECKED, 1, "L+1");
        assertThat(row(result, 4).duplicate()).isNull();
        assertThat(row(result, 5).duplicate()).isNull();
    }

    @ParameterizedTest
    @CsvSource({
            "2026-11-30, 2026-12-01", "2026-12-01, 2026-11-30",
            "2025-12-31, 2026-01-01", "2026-01-01, 2025-12-31",
            "2028-02-29, 2028-03-01"})
    void monthAndYearBoundariesAreOneDayApart(String ledgerDate, String candidateDate) {
        ledger(ledgerDate, EXPENSE, 1000, "L");

        UploadResult.Completed result = unchecked(candidate(1, candidateDate, 1000, "C"));

        assertMatches(result, 1, DuplicateStatus.UNCHECKED, 1, "L");
    }

    @Test
    void differentTypeOrOneWonDifferenceIsNotSimilar() {
        ledger("2026-12-10", INCOME, 1000, "income");
        ledger("2026-12-10", EXPENSE, 1999, "less");
        ledger("2026-12-10", EXPENSE, 2001, "more");
        ledger("2026-12-10", EXPENSE, 3000, "same");

        UploadResult.Completed result = unchecked(
                candidate(1, "2026-12-10", 1000, "C1"), candidate(2, "2026-12-10", 2000, "C2"),
                candidate(3, "2026-12-10", 3000, "C3"));

        assertThat(row(result, 1).duplicate()).isNull();
        assertThat(row(result, 2).duplicate()).isNull();
        assertMatches(result, 3, DuplicateStatus.UNCHECKED, 1, "same");
    }

    @Test
    void candidatesWithoutDateOrAmountAreNotComparedButBlankTypeIs() {
        ledger("2026-12-10", EXPENSE, 1000, "L");
        LocalDate date = LocalDate.of(2026, 12, 10);

        UploadResult.Completed result = unchecked(
                new UploadCandidate(1, EXPENSE, null, 1000L, null, false, "no date", null, List.of(), null),
                blank(2, "2026-12-10", 1000, "no type"),
                new UploadCandidate(3, EXPENSE, date, null, null, false, "no amount", null, List.of(), null),
                candidate(4, "2026-12-10", 1000, "C4"));

        assertThat(result.candidates()).extracting(UploadCandidate::duplicate).filteredOn(d -> d != null).hasSize(2);
        assertMatches(result, 2, DuplicateStatus.UNCHECKED, 1, "L");
        // 날짜나 금액이 없는 앞선 행은 상대도 되지 않는다
        assertMatches(result, 4, DuplicateStatus.UNCHECKED, 2, "L", "no type");
    }

    // ---- 유형이 빈 거래 ----

    @Test
    void blankTypeCandidateIsSimilarToExpenseIncomeAndBothLedgers() {
        ledger("2026-12-10", EXPENSE, 1000, "expense only");
        ledger("2026-12-10", INCOME, 2000, "income only");
        ledger("2026-12-10", EXPENSE, 3000, "both expense");
        ledger("2026-12-10", INCOME, 3000, "both income");

        UploadResult.Completed result = unchecked(blank(1, "2026-12-10", 1000, "C1"),
                blank(2, "2026-12-10", 2000, "C2"), blank(3, "2026-12-10", 3000, "C3"));

        assertMatches(result, 1, DuplicateStatus.UNCHECKED, 1, "expense only");
        assertMatches(result, 2, DuplicateStatus.UNCHECKED, 1, "income only");
        assertMatches(result, 3, DuplicateStatus.UNCHECKED, 2, "both expense", "both income");
        // 후보의 유형은 추측해 채우지 않는다
        assertThat(result.candidates()).extracting(UploadCandidate::type).containsOnlyNulls();
    }

    @Test
    void typedAndBlankRowsAreSimilarInEitherOrder() {
        UploadResult.Completed result = unchecked(
                candidate(1, "2026-12-10", 1000, "typed first"), blank(2, "2026-12-11", 1000, "blank later"),
                blank(3, "2026-12-10", 2000, "blank first"),
                typed(4, INCOME, "2026-12-10", 2000, "typed later"));

        assertThat(row(result, 1).duplicate()).isNull();
        assertMatches(result, 2, DuplicateStatus.UNCHECKED, 1, "typed first");
        assertThat(row(result, 3).duplicate()).isNull();
        assertThat(duplicateOf(result, 4).matches()).containsExactly(new DuplicateMatch(DuplicateSource.FILE, 3,
                LocalDate.of(2026, 12, 10), null, 2000L, "blank first", null));
    }

    @Test
    void onlyTheLaterOfTwoBlankRowsIsMarked() {
        UploadResult.Completed result = unchecked(blank(2, "2026-12-10", 5000, "first"),
                blank(3, "2026-12-10", 5000, "second"));

        assertThat(row(result, 2).duplicate()).isNull();
        assertMatches(result, 3, DuplicateStatus.UNCHECKED, 1, "first");
        assertThat(duplicateOf(result, 3).matches().getFirst().type()).isNull();
    }

    @Test
    void rowsOfDifferentTypesStayUnsimilar() {
        ledger("2026-12-10", INCOME, 1000, "income");

        UploadResult.Completed result = unchecked(candidate(1, "2026-12-10", 1000, "expense"),
                typed(2, INCOME, "2026-12-10", 2000, "income row"), candidate(3, "2026-12-10", 2000, "expense row"));

        assertThat(result.candidates()).extracting(UploadCandidate::duplicate).containsOnlyNulls();
    }

    @Test
    void blankTypeDoesNotCompareWithoutDateOrAmount() {
        ledger("2026-12-10", EXPENSE, 1000, "L");

        DuplicatePairs pairs = checker.findPairs(userId, List.of(
                new UploadCandidate(1, null, null, 1000L, null, false, "no date", null, List.of(), null),
                new UploadCandidate(2, null, LocalDate.of(2026, 12, 10), null, null, false, "no amount", null,
                        List.of(), null)));

        assertThat(pairs.isEmpty()).isTrue();
    }

    @Test
    void blankTypeDoesNotSeeOtherMembersLedgers() throws Exception {
        long otherId = signupAndGetId(uniqueEmail());
        ledgerOf(otherId, "2026-12-10", EXPENSE, 1000, "other expense");
        ledgerOf(otherId, "2026-12-10", INCOME, 1000, "other income");
        ledger("2026-12-10", INCOME, 2000, "mine");

        UploadResult.Completed result = unchecked(blank(1, "2026-12-10", 1000, "C1"),
                blank(2, "2026-12-10", 2000, "C2"));

        assertThat(row(result, 1).duplicate()).isNull();
        assertMatches(result, 2, DuplicateStatus.UNCHECKED, 1, "mine");
    }

    @Test
    void blankTypeKeepsTheOrderOfDistanceThenLedgerThenRowAcrossTypes() {
        // 날짜가 하루 먼 거래를 먼저 넣어 id가 가장 작다
        ledger("2026-12-11", INCOME, 1000, "L far");
        ledger("2026-12-10", INCOME, 1000, "L income");
        ledger("2026-12-10", EXPENSE, 1000, "L expense");

        UploadResult.Completed result = check(typed(2, INCOME, "2026-12-10", 1000, "F income"),
                blank(3, "2026-12-10", 1000, "F blank"), candidate(4, "2026-12-10", 1000, "F expense"),
                blank(9, "2026-12-10", 1000, "target"));

        assertThat(ai.asked()).filteredOn(p -> p.row().memo().equals("target")).extracting(p -> p.other().memo())
                .containsExactly("L income", "L expense", "F income", "F blank", "F expense", "L far");
        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.DONE);
        assertMatches(unchecked(typed(2, INCOME, "2026-12-10", 1000, "F income"),
                        blank(3, "2026-12-10", 1000, "F blank"), candidate(4, "2026-12-10", 1000, "F expense"),
                        blank(9, "2026-12-10", 1000, "target")),
                9, DuplicateStatus.UNCHECKED, 6, "L income", "L expense", "F income");
    }

    @Test
    void typedRowMergesBlankAndSameTypeRowsInRowOrder() {
        UploadResult.Completed result = unchecked(blank(2, "2026-12-10", 1000, "blank"),
                candidate(3, "2026-12-10", 1000, "expense"), typed(4, INCOME, "2026-12-10", 1000, "income"),
                candidate(5, "2026-12-10", 1000, "target"));

        assertMatches(result, 5, DuplicateStatus.UNCHECKED, 2, "blank", "expense");
    }

    @Test
    void blankRowsAskAtMostFortyPairs() {
        for (int i = 1; i <= 41; i++) {
            ledger("2026-12-10", i % 2 == 0 ? INCOME : EXPENSE, i, "L" + i);
        }
        List<UploadCandidate> candidates = IntStream.rangeClosed(1, 41)
                .mapToObj(i -> blank(i, "2026-12-10", i, "C" + i)).toList();

        UploadResult.Completed result = check(candidates);

        assertThat(ai.requests).hasSize(4);
        assertThat(ai.asked()).hasSize(40);
        assertThat(result.candidates().subList(0, 40)).extracting(UploadCandidate::duplicate).containsOnlyNulls();
        assertMatches(result, 41, DuplicateStatus.UNCHECKED, 1, "L41");
    }

    @Test
    void unknownTypeIsSentAsNullAndExplainedInThePrompt() {
        check(blank(1, "2026-12-10", 1000, "first"), blank(2, "2026-12-10", 1000, "second"));

        assertThat(ai.requests).hasSize(1);
        AiRequest<?> request = ai.requests.getFirst();
        JsonNode pair = JSON.readTree(request.userText()).path("pairs").get(0);
        for (String side : List.of("row", "other")) {
            assertThat(pair.get(side).propertyNames()).contains("type");
            assertThat(pair.get(side).get("type").isNull()).as(side).isTrue();
        }
        assertThat(request.systemPrompt())
                .contains("두 거래는 금액이 같고 날짜가 하루 안쪽이다. type이 null이면 수입인지 지출인지 모르는 거래다. "
                        + "유형을 모른다는 것만으로 같거나 다르다고 판단하지 않는다.")
                .doesNotContain("유형과 금액이 같고");
    }

    @Test
    void pairsAreEmptyOnlyWhenNothingIsSimilar() {
        List<UploadCandidate> candidates = List.of(candidate(1, "2026-12-10", 1000, "C1"),
                candidate(2, "2026-12-10", 2000, "C2"));

        assertThat(checker.findPairs(userId, candidates).isEmpty()).isTrue();

        ledger("2026-12-10", EXPENSE, 2000, "L");

        assertThat(checker.findPairs(userId, candidates).isEmpty()).isFalse();
    }

    @Test
    void otherMembersLedgersAreNotCompared() throws Exception {
        long otherId = signupAndGetId(uniqueEmail());
        ledgerOf(otherId, "2026-12-10", EXPENSE, 1000, "other member");
        ledger("2026-12-10", EXPENSE, 2000, "mine");

        UploadResult.Completed result = unchecked(candidate(1, "2026-12-10", 1000, "C1"),
                candidate(2, "2026-12-10", 2000, "C2"));

        assertThat(row(result, 1).duplicate()).isNull();
        assertMatches(result, 2, DuplicateStatus.UNCHECKED, 1, "mine");
    }

    // ---- 상대의 값과 순서 ----

    @Test
    void ledgerMatchCarriesTheValuesOfTheTimeItWasRead() {
        long ledgerId = ledger("2026-12-09", EXPENSE, 12000, "행복식당 점심");
        List<UploadCandidate> candidates = List.of(candidate(7, "2026-12-10", 12000, "행복식당"));
        DuplicatePairs pairs = checker.findPairs(userId, candidates);
        jdbc.update("UPDATE ledgers SET memo = 'changed' WHERE id = ?", ledgerId);

        UploadResult.Completed result = checker.markUnchecked(candidates, pairs);

        assertThat(duplicateOf(result, 7).matches()).containsExactly(new DuplicateMatch(DuplicateSource.LEDGER, null,
                LocalDate.of(2026, 12, 9), EXPENSE, 12000L, "행복식당 점심", categoryName(userId)));
    }

    @Test
    void onlyTheLaterOfTwoSimilarRowsIsMarked() {
        UploadResult.Completed result = unchecked(
                withCategory(candidate(2, "2026-12-10", 5000, "first"), categoryId(userId)),
                candidate(3, "2026-12-11", 5000, "second"));

        assertThat(row(result, 2).duplicate()).isNull();
        assertThat(duplicateOf(result, 3).matches()).containsExactly(new DuplicateMatch(DuplicateSource.FILE, 2,
                LocalDate.of(2026, 12, 10), EXPENSE, 5000L, "first", categoryName(userId)));
    }

    @Test
    void categoryNameOfACandidateIsNullWhenTheCategoryIsNotMine() throws Exception {
        long otherId = signupAndGetId(uniqueEmail());

        UploadResult.Completed result = unchecked(
                withCategory(candidate(2, "2026-12-10", 5000, "a"), categoryId(otherId)),
                candidate(3, "2026-12-10", 5000, "b"),
                candidate(4, "2026-12-10", 5000, "c"));

        assertThat(duplicateOf(result, 4).matches()).extracting(DuplicateMatch::memo, DuplicateMatch::categoryName)
                .containsExactly(tuple("a", null), tuple("b", null));
    }

    @Test
    void matchesAreOrderedByDateDistanceThenLedgerFirstAndLimitedToThree() {
        // 날짜가 뒤인 거래를 먼저 넣어 id가 작다. 거리가 같은 내 거래끼리는 id 순이다
        ledger("2026-12-11", EXPENSE, 1000, "ledger A");
        ledger("2026-12-09", EXPENSE, 1000, "ledger B");

        UploadResult.Completed result = unchecked(
                candidate(2, "2026-12-09", 1000, "file far"),
                candidate(3, "2026-12-10", 1000, "file near"),
                candidate(5, "2026-12-10", 1000, "target"));

        assertMatches(result, 5, DuplicateStatus.UNCHECKED, 4, "file near", "ledger A", "ledger B");
    }

    @Test
    void pairsAreAskedInRowOrderThenByDateDistance() {
        ledger("2026-12-11", EXPENSE, 1000, "L far");
        ledger("2026-12-10", EXPENSE, 1000, "L near");

        check(candidate(2, "2026-12-10", 1000, "R2"), candidate(3, "2026-12-10", 1000, "R3"));

        assertThat(ai.asked()).extracting(p -> p.row().memo(), p -> p.other().memo()).containsExactly(
                tuple("R2", "L near"), tuple("R2", "L far"),
                tuple("R3", "L near"), tuple("R3", "R2"), tuple("R3", "L far"));
        assertThat(ai.asked()).extracting(AskedPair::no).doesNotHaveDuplicates();
    }

    // ---- AI의 판단 ----

    @Test
    void suspectedRowShowsOnlySuspectedMatchesAndTheReasonOfTheFirst() {
        ledger("2026-12-10", EXPENSE, 1000, "L1");
        ledger("2026-12-10", EXPENSE, 1000, "L2");
        ledger("2026-12-11", EXPENSE, 1000, "L3");
        ai.judge((pair, call) -> pair.other().memo().equals("L1") ? no(pair) : yes(pair, "why " + pair.other().memo()));

        UploadResult.Completed result = check(candidate(1, "2026-12-10", 1000, "C"));

        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.DONE);
        assertMatches(result, 1, DuplicateStatus.SUSPECTED, 2, "L2", "L3");
        assertThat(duplicateOf(result, 1).reason()).isEqualTo("why L2");
    }

    @Test
    void fourSuspectedCounterpartsKeepThreeMatchesAndCountFour() {
        for (int i = 1; i <= 4; i++) {
            ledger("2026-12-10", EXPENSE, 1000, "L" + i);
        }
        ai.judge((pair, call) -> yes(pair, "same"));

        UploadResult.Completed result = check(candidate(1, "2026-12-10", 1000, "C"));

        assertMatches(result, 1, DuplicateStatus.SUSPECTED, 4, "L1", "L2", "L3");
    }

    @Test
    void reasonIsCutTo200Characters() {
        ledger("2026-12-10", EXPENSE, 1000, "L");
        ai.judge((pair, call) -> yes(pair, "가".repeat(200) + "나".repeat(50)));

        UploadResult.Completed result = check(candidate(1, "2026-12-10", 1000, "C"));

        assertThat(duplicateOf(result, 1).reason()).isEqualTo("가".repeat(200));
    }

    @Test
    void rowIsNotMarkedWhenEveryPairIsAnsweredNo() {
        ledger("2026-12-10", EXPENSE, 1000, "L");

        UploadResult.Completed result = check(candidate(1, "2026-12-10", 1000, "C"));

        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.DONE);
        assertThat(ai.requests).hasSize(1);
        assertThat(row(result, 1).duplicate()).isNull();
    }

    @Test
    void unansweredPairsMakeTheRowUncheckedWithOnlyThosePairs() {
        ledger("2026-12-10", EXPENSE, 1000, "answered");
        ledger("2026-12-11", EXPENSE, 1000, "skipped");
        ai.judge((pair, call) -> pair.other().memo().equals("skipped") ? List.of() : no(pair));

        UploadResult.Completed result = check(candidate(1, "2026-12-10", 1000, "C"));

        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.DONE);
        assertMatches(result, 1, DuplicateStatus.UNCHECKED, 1, "skipped");
        assertThat(duplicateOf(result, 1).reason()).isNull();
    }

    /** 제안: 이유 없는 의심은 '중복 의심에는 이유가 있다'를 지킬 수 없으므로 확인하지 못한 것으로 둔다. */
    @ParameterizedTest
    @ValueSource(strings = {"null", "", "   "})
    void suspicionWithoutAReasonCountsAsUnchecked(String reason) {
        ledger("2026-12-10", EXPENSE, 1000, "L1");
        ledger("2026-12-11", EXPENSE, 2000, "L2");
        ledger("2026-12-10", EXPENSE, 2000, "L3");
        String blank = "null".equals(reason) ? null : reason;
        ai.judge((pair, call) -> pair.other().memo().equals("L2") ? yes(pair, "real") : yes(pair, blank));

        UploadResult.Completed result = check(candidate(1, "2026-12-10", 1000, "C1"),
                candidate(2, "2026-12-10", 2000, "C2"));

        assertMatches(result, 1, DuplicateStatus.UNCHECKED, 1, "L1");
        assertThat(duplicateOf(result, 1).reason()).isNull();
        // 이유가 있는 의심만 남고, 그 첫 항목의 이유를 쓴다
        assertMatches(result, 2, DuplicateStatus.SUSPECTED, 1, "L2");
        assertThat(duplicateOf(result, 2).reason()).isEqualTo("real");
    }

    @Test
    void pairNumbersOutsideTheSentRangeAreIgnored() {
        ledger("2026-12-10", EXPENSE, 1000, "L");
        ai.judge((pair, call) -> List.of(answer(-1, true, "x"), answer(0, true, "x"), answer(pair.no() + 1000, true, "x"),
                answer(null, true, "x")));

        UploadResult.Completed result = check(candidate(1, "2026-12-10", 1000, "C"));

        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.DONE);
        assertMatches(result, 1, DuplicateStatus.UNCHECKED, 1, "L");
    }

    @Test
    void numbersOfTheFirstCallAreIgnoredInTheSecondCall() {
        List<UploadCandidate> candidates = singlePairs(11);
        List<Integer> firstNumbers = new ArrayList<>();
        ai.judge((pair, call) -> {
            if (call == 1) {
                firstNumbers.add(pair.no());
                return no(pair);
            }
            List<DuplicateAnswer.PairAnswer> answers = new ArrayList<>(no(pair));
            firstNumbers.stream().filter(number -> number != pair.no())
                    .forEach(number -> answers.add(answer(number, true, "late")));
            return answers;
        });

        UploadResult.Completed result = check(candidates);

        assertThat(ai.requests).hasSize(2);
        assertThat(result.candidates()).extracting(UploadCandidate::duplicate).containsOnlyNulls();
    }

    @Test
    void repeatedPairNumberIsNotTrusted() {
        ledger("2026-12-10", EXPENSE, 1000, "repeated");
        ledger("2026-12-11", EXPENSE, 1000, "once");
        ai.judge((pair, call) -> pair.other().memo().equals("once") ? no(pair)
                : List.of(answer(pair.no(), true, "yes"), answer(pair.no(), false, null)));

        UploadResult.Completed result = check(candidate(1, "2026-12-10", 1000, "C"));

        assertMatches(result, 1, DuplicateStatus.UNCHECKED, 1, "repeated");
    }

    @Test
    void missingJudgementOrMissingListLeavesThePairUnchecked() {
        ledger("2026-12-10", EXPENSE, 1000, "L");
        ai.judge((pair, call) -> List.of(answer(pair.no(), null, "x")));

        assertMatches(check(candidate(1, "2026-12-10", 1000, "C")), 1, DuplicateStatus.UNCHECKED, 1, "L");

        ai.reset();
        ai.respond(call -> new DuplicateAnswer(null));

        assertMatches(check(candidate(1, "2026-12-10", 1000, "C")), 1, DuplicateStatus.UNCHECKED, 1, "L");
    }

    // ---- 쌍의 상한과 호출 수 ----

    @ParameterizedTest
    @CsvSource({"10, 1, 10", "11, 2, 1", "20, 2, 10", "21, 3, 1", "40, 4, 10", "41, 4, 10", "65, 4, 10"})
    void asksAtMostFortyPairsInCallsOfTen(int pairCount, int calls, int lastCallSize) {
        List<UploadCandidate> candidates = singlePairs(pairCount);

        UploadResult.Completed result = check(candidates);

        assertThat(ai.requests).hasSize(calls);
        // 마지막 호출 앞의 호출은 모두 10쌍이다
        assertThat(IntStream.rangeClosed(1, calls).map(call -> ai.pairsOfCall(call).size()).boxed())
                .containsExactlyElementsOf(IntStream.rangeClosed(1, calls)
                        .mapToObj(call -> call < calls ? 10 : lastCallSize).toList());
        assertThat(ai.asked()).extracting(p -> p.row().memo()).containsExactlyElementsOf(
                candidates.stream().limit(40).map(UploadCandidate::memo).toList());
        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.DONE);
        assertThat(result.candidates()).filteredOn(c -> c.duplicate() != null)
                .extracting(UploadCandidate::rowNumber)
                .containsExactlyElementsOf(IntStream.rangeClosed(41, pairCount).boxed().toList());
        assertThat(result.candidates()).filteredOn(c -> c.duplicate() != null)
                .extracting(c -> c.duplicate().status()).allMatch(status -> status == DuplicateStatus.UNCHECKED);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void rowCrossingTheFortyPairLimitShowsTheSuspectedOrElseTheUnasked(boolean suspected) {
        List<UploadCandidate> candidates = new ArrayList<>(singlePairs(39));
        for (int i = 1; i <= 3; i++) {
            ledger("2026-12-10", EXPENSE, 900_000, "X" + i);
        }
        candidates.add(candidate(40, "2026-12-10", 900_000, "crossing"));
        ai.judge((pair, call) -> suspected && pair.other().memo().equals("X1") ? yes(pair, "same") : no(pair));

        UploadResult.Completed result = check(candidates);

        assertThat(ai.asked()).hasSize(40);
        if (suspected) {
            assertMatches(result, 40, DuplicateStatus.SUSPECTED, 1, "X1");
        } else {
            assertMatches(result, 40, DuplicateStatus.UNCHECKED, 2, "X2", "X3");
        }
    }

    @Test
    void pairNumbersRunOnAcrossCallsAndEveryAnswerMarksItsOwnRow() {
        List<UploadCandidate> candidates = singlePairs(40);
        // 호출마다 다르게 판단한다: 1번은 의심, 2번은 아님, 3번은 의심, 4번은 무응답
        ai.judge((pair, call) -> switch (call) {
            case 1, 3 -> yes(pair, "call " + call);
            case 2 -> no(pair);
            default -> List.of();
        });

        UploadResult.Completed result = check(candidates);

        assertThat(ai.requests).hasSize(4);
        assertThat(ai.asked()).extracting(AskedPair::no)
                .containsExactlyElementsOf(IntStream.rangeClosed(1, 40).boxed().toList());
        for (int row = 1; row <= 10; row++) {
            assertMatches(result, row, DuplicateStatus.SUSPECTED, 1, "L" + row);
            assertThat(duplicateOf(result, row).reason()).isEqualTo("call 1");
        }
        for (int row = 11; row <= 20; row++) {
            assertThat(row(result, row).duplicate()).isNull();
        }
        for (int row = 21; row <= 30; row++) {
            assertMatches(result, row, DuplicateStatus.SUSPECTED, 1, "L" + row);
            assertThat(duplicateOf(result, row).reason()).isEqualTo("call 3");
        }
        for (int row = 31; row <= 40; row++) {
            assertMatches(result, row, DuplicateStatus.UNCHECKED, 1, "L" + row);
        }
    }

    @Test
    void numbersOfOtherCallsAreIgnoredInEveryCall() {
        List<UploadCandidate> candidates = singlePairs(40);
        ai.judge((pair, call) -> {
            List<DuplicateAnswer.PairAnswer> answers = new ArrayList<>(no(pair));
            List<Integer> own = ai.pairsOfCall(call).stream().map(AskedPair::no).toList();
            // 호출의 첫 쌍에 답할 때 다른 호출의 번호를 모두 의심으로 덧붙인다
            if (pair.no() == own.getFirst()) {
                IntStream.rangeClosed(1, 40).filter(number -> !own.contains(number))
                        .forEach(number -> answers.add(answer(number, true, "other call")));
            }
            return answers;
        });

        UploadResult.Completed result = check(candidates);

        assertThat(ai.requests).hasSize(4);
        assertThat(result.candidates()).extracting(UploadCandidate::duplicate).containsOnlyNulls();
    }

    // ---- 실패와 중단 ----

    @ParameterizedTest
    @CsvSource({"1, TIMEOUT", "2, INVALID_FORMAT", "2, PROVIDER_ERROR", "3, TIMEOUT", "4, PROVIDER_ERROR"})
    void anyFailedCallDiscardsEveryJudgement(int failingCall, AiFailureType failure) {
        List<UploadCandidate> candidates = new ArrayList<>(singlePairs(45));
        candidates.add(candidate(46, "2026-12-10", 999_999, "alone"));
        ai.judge((pair, call) -> {
            if (call == failingCall) {
                throw new AiCallException(failure);
            }
            return yes(pair, "same");
        });

        UploadResult.Completed result = check(candidates);

        assertThat(ai.requests).hasSize(failingCall);
        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.FAILED);
        assertThat(result.candidates().subList(0, 45)).allSatisfy(candidate -> {
            assertThat(candidate.duplicate()).isNotNull();
            assertThat(candidate.duplicate().status()).isEqualTo(DuplicateStatus.UNCHECKED);
            assertThat(candidate.duplicate().reason()).isNull();
            assertThat(candidate.duplicate().matchCount()).isEqualTo(1);
        });
        assertThat(row(result, 46).duplicate()).isNull();
        assertThat(result).isEqualTo(checker.markUnchecked(candidates, checker.findPairs(userId, candidates)));
    }

    @Test
    void otherExceptionsAreThrownAsTheyAre() {
        ledger("2026-12-10", EXPENSE, 1000, "L");
        List<RuntimeException> failures = List.of(new IllegalStateException("boom"),
                new ApplicationException(SystemExceptionCode.NOT_FOUND));

        for (RuntimeException failure : failures) {
            ai.reset();
            ai.respond(call -> {
                throw failure;
            });

            assertThatThrownBy(() -> check(candidate(1, "2026-12-10", 1000, "C"))).isSameAs(failure);
        }
    }

    @Test
    void stopsWithoutCallingAiWhenInactiveBeforeTheFirstCall() {
        List<UploadCandidate> candidates = singlePairs(21);
        DuplicatePairs pairs = checker.findPairs(userId, candidates);

        Optional<UploadResult.Completed> result = checker.check(candidates, pairs, () -> false);

        assertThat(result).isEmpty();
        assertThat(ai.requests).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3, 4})
    void stopsWithoutFurtherCallsWhenInactiveBeforeALaterCall(int inactiveBefore) {
        List<UploadCandidate> candidates = singlePairs(40);
        DuplicatePairs pairs = checker.findPairs(userId, candidates);
        AtomicInteger checks = new AtomicInteger();

        Optional<UploadResult.Completed> result = checker.check(candidates, pairs,
                () -> checks.incrementAndGet() < inactiveBefore);

        assertThat(result).isEmpty();
        assertThat(ai.requests).hasSize(inactiveBefore - 1);
    }

    @Test
    void markUncheckedMarksEverySimilarRowWithoutCallingAi() {
        List<UploadCandidate> candidates = new ArrayList<>(singlePairs(45));
        candidates.add(candidate(46, "2026-12-10", 999_999, "alone"));

        UploadResult.Completed result = checker.markUnchecked(candidates, checker.findPairs(userId, candidates));

        assertThat(ai.requests).isEmpty();
        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.FAILED);
        assertThat(result.candidates().subList(0, 45)).extracting(UploadCandidate::duplicate)
                .allMatch(d -> d != null && d.status() == DuplicateStatus.UNCHECKED);
        assertThat(row(result, 46).duplicate()).isNull();
    }

    // ---- AI에 보내는 것, 트랜잭션, 로그, 후보 보존 ----

    @Test
    void requestContainsOnlyTheTwoTransactionsOfEachPair(CapturedOutput output) {
        long myCategory = categoryId(userId);
        ledger("2026-12-09", EXPENSE, 12000, "L-MEMO-31ab");
        ledger("2026-12-20", EXPENSE, 777, "UNRELATED-55cd");
        UploadCandidate candidate = new UploadCandidate(7, EXPENSE, LocalDate.of(2026, 12, 10), 12000L, myCategory,
                true, "C-MEMO-92ef", "카드", List.of(), null);

        check(candidate);

        assertThat(ai.requests).hasSize(1);
        AiRequest<?> request = ai.requests.get(0);
        assertThat(request.feature()).isEqualTo(AiFeature.UPLOAD_SCAN);
        assertThat(request.images()).isEmpty();
        assertThat(request.resultType()).isEqualTo(DuplicateAnswer.class);
        assertThat(request.systemPrompt()).containsPattern("[가-힣]").contains("지시")
                .doesNotContain("C-MEMO-92ef", "L-MEMO-31ab");
        assertThat(request.userText()).doesNotContain(email, "UNRELATED-55cd", ".xlsx", ".csv");

        JsonNode root = JSON.readTree(request.userText());
        assertThat(root.propertyNames()).containsExactly("pairs");
        JsonNode pair = root.get("pairs").get(0);
        assertThat(pair.propertyNames()).containsExactlyInAnyOrder("pair", "row", "other");
        for (String side : List.of("row", "other")) {
            assertThat(pair.get(side).propertyNames()).containsExactlyInAnyOrder("date", "type", "amount", "memo",
                    "category", "paymentMethod");
        }
        assertThat(ai.asked()).singleElement().satisfies(asked -> {
            assertThat(asked.row()).isEqualTo(
                    new Side("2026-12-10", "EXPENSE", 12000, "C-MEMO-92ef", categoryName(userId), "카드"));
            assertThat(asked.other()).isEqualTo(
                    new Side("2026-12-09", "EXPENSE", 12000, "L-MEMO-31ab", categoryName(userId), "현금"));
        });
    }

    @Test
    void everyCallGoesThroughTheReservedExecutorOutsideATransaction(CapturedOutput output) {
        check(singlePairs(40));

        assertThat(ai.transactionActive).containsExactly(false, false, false, false);
        assertThat(output.getAll().lines().filter(line -> line.contains("ai call feature=UPLOAD_SCAN result=SUCCESS")))
                .hasSize(4);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM ai_usages WHERE user_id = ?", Integer.class, userId))
                .isZero();
    }

    @Test
    void memoAndReasonAreNotLogged(CapturedOutput output) {
        ledger("2026-12-10", EXPENSE, 1000, "L-SECRET-41ac");
        ai.judge((pair, call) -> yes(pair, "REASON-SECRET-77be"));

        UploadResult.Completed result = check(candidate(1, "2026-12-10", 1000, "C-SECRET-90df"));

        assertThat(duplicateOf(result, 1).reason()).isEqualTo("REASON-SECRET-77be");
        assertThat(output.getAll()).contains("ai call ")
                .doesNotContain("L-SECRET-41ac", "C-SECRET-90df", "REASON-SECRET-77be");
    }

    @Test
    void candidateOrderAndOtherValuesDoNotChange() {
        ledger("2026-12-10", EXPENSE, 1000, "L");
        ai.judge((pair, call) -> yes(pair, "same"));
        UploadCandidate full = new UploadCandidate(9, EXPENSE, LocalDate.of(2026, 12, 10), 1000L, categoryId(userId),
                true, "C", "카드", List.of(new CandidateError("memo", "오류")), null);
        UploadCandidate empty = new UploadCandidate(3, null, null, null, null, false, null, null,
                List.of(new CandidateError("amount", "오류")), null);
        UploadCandidate alone = candidate(5, "2026-12-10", 2000, "alone");

        UploadResult.Completed result = check(full, empty, alone);

        assertThat(result.candidates()).extracting(UploadCandidate::rowNumber).containsExactly(9, 3, 5);
        assertThat(result.candidates().get(0).duplicate()).isNotNull();
        assertThat(result.candidates().get(0)).usingRecursiveComparison().ignoringFields("duplicate").isEqualTo(full);
        assertThat(result.candidates().subList(1, 3)).containsExactly(empty, alone);
    }

    // ---- 숫자 가림 ----

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "승인 1234|승인 9999",
        "신한 1234-5678|신한 9999-9999",
        "110-123-456789|999-999-999999",
        "카드 1-2-3-4|카드 9-9-9-9",
        "12-34 입금|99-99 입금",
        "1234- 그리고 -5678|9999- 그리고 -9999",
        "１２３４ 계좌|9999 계좌",
        "12３4|9999",
        "１２３４-５６７８|9999-9999",
        "1234 와 12|9999 와 12",
    })
    void fourOrMoreDigitsOfMemoAndPaymentMethodAreMaskedForAi(String original, String masked) {
        assertSentTexts(original, masked);
    }

    @ParameterizedTest
    @CsvSource({"1호점", "2호점", "12-3", "1-23", "승인 123", "１２３", "12 34", "123원 456개"})
    void threeOrFewerDigitsAreSentAsTheyAre(String text) {
        assertSentTexts(text, text);
    }

    @Test
    void digitsAreMaskedBeforeTheMemoIsCutTo200Characters() {
        ledger("2026-12-10", EXPENSE, 1000, "L");

        check(candidate(1, "2026-12-10", 1000, "가".repeat(197) + "12345678"));

        assertThat(ai.asked()).singleElement()
                .satisfies(asked -> assertThat(asked.row().memo()).isEqualTo("가".repeat(197) + "999"));
    }

    @Test
    void digitsOfDateAmountAndCategoryNameAreNotMasked() {
        jdbc.update("UPDATE categories SET name = '통장1234' WHERE id = ?", categoryId(userId));
        ledger("2026-12-10", EXPENSE, 123456, "L 5678");

        check(withCategory(candidate(1, "2026-12-10", 123456, "C 5678"), categoryId(userId)));

        assertThat(ai.asked()).singleElement().satisfies(asked -> {
            assertThat(asked.row()).isEqualTo(
                    new Side("2026-12-10", "EXPENSE", 123456, "C 9999", "통장1234", null));
            assertThat(asked.other()).isEqualTo(
                    new Side("2026-12-10", "EXPENSE", 123456, "L 9999", "통장1234", "현금"));
        });
    }

    @Test
    void candidatesAndMatchesKeepTheOriginalDigits() {
        ledger("2026-12-10", EXPENSE, 1000, "신한 1234-5678");
        ai.judge((pair, call) -> yes(pair, "same"));
        UploadCandidate candidate = new UploadCandidate(1, EXPENSE, LocalDate.of(2026, 12, 10), 1000L, null, false,
                "국민 110-123-456789", "카드 9876", List.of(), null);

        UploadResult.Completed result = check(candidate);

        assertThat(result.candidates().getFirst()).usingRecursiveComparison().ignoringFields("duplicate")
                .isEqualTo(candidate);
        assertMatches(result, 1, DuplicateStatus.SUSPECTED, 1, "신한 1234-5678");
    }

    private void assertSentTexts(String original, String sent) {
        // 날짜와 메모가 모두 같으면 AI에 묻지 않으므로 하루 앞 거래를 둔다
        long ledgerId = ledger("2026-12-09", EXPENSE, 1000, original);
        jdbc.update("UPDATE ledgers SET payment_method = ? WHERE id = ?", original, ledgerId);

        check(new UploadCandidate(1, EXPENSE, LocalDate.of(2026, 12, 10), 1000L, null, false, original, original,
                List.of(), null));

        assertThat(ai.asked()).singleElement().satisfies(asked -> {
            assertThat(asked.row().memo()).isEqualTo(sent);
            assertThat(asked.row().paymentMethod()).isEqualTo(sent);
            assertThat(asked.other().memo()).isEqualTo(sent);
            assertThat(asked.other().paymentMethod()).isEqualTo(sent);
        });
    }

    // ---- 규모 ----

    @Test
    void queryCountDoesNotGrowWithTheNumberOfCandidates() {
        ledger("2026-12-10", EXPENSE, 1, "L");
        Statistics statistics = statistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();

        DuplicatePairs few = checker.findPairs(userId, distinctAmounts(2));
        long queriesForFew = statistics.getPrepareStatementCount();
        statistics.clear();
        DuplicatePairs many = checker.findPairs(userId, distinctAmounts(1000));
        long queriesForMany = statistics.getPrepareStatementCount();

        assertThat(few.isEmpty()).isFalse();
        assertThat(many.isEmpty()).isFalse();
        assertThat(queriesForMany).isEqualTo(queriesForFew).isBetween(1L, 3L);
    }

    @Test
    void thousandRowsOfTheSameDayAndAmountFinishInTime() {
        List<UploadCandidate> candidates = IntStream.rangeClosed(1, 1000)
                .mapToObj(i -> candidate(i, "2026-12-10", 1000, "R" + i)).toList();

        UploadResult.Completed result = assertTimeout(Duration.ofSeconds(10), () -> {
            DuplicatePairs pairs = checker.findPairs(userId, candidates);
            return checker.check(candidates, pairs, () -> true).orElseThrow();
        });

        assertThat(ai.requests).hasSize(4);
        assertThat(row(result, 1).duplicate()).isNull();
        assertThat(row(result, 9).duplicate()).isNull();
        // 2~9행이 36쌍이므로 10행의 9쌍 중 4쌍까지 묻는다
        assertMatches(result, 10, DuplicateStatus.UNCHECKED, 5, "R5", "R6", "R7");
        assertMatches(result, 1000, DuplicateStatus.UNCHECKED, 999, "R1", "R2", "R3");
    }

    @Test
    void thousandBlankTypeRowsKeepTheQueryCountAndFinishInTime() {
        ledger("2026-12-10", EXPENSE, 1, "L");
        Statistics statistics = statistics();
        statistics.setStatisticsEnabled(true);
        statistics.clear();
        checker.findPairs(userId, distinctAmounts(2));
        long queriesForTyped = statistics.getPrepareStatementCount();
        statistics.clear();
        checker.findPairs(userId, IntStream.rangeClosed(1, 1000)
                .mapToObj(i -> blank(i, "2026-12-10", i, "C" + i)).toList());
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(queriesForTyped);

        List<UploadCandidate> candidates = IntStream.rangeClosed(1, 1000)
                .mapToObj(i -> blank(i, "2026-12-10", 1000, "R" + i)).toList();

        UploadResult.Completed result = assertTimeout(Duration.ofSeconds(10), () -> {
            DuplicatePairs pairs = checker.findPairs(userId, candidates);
            return checker.check(candidates, pairs, () -> true).orElseThrow();
        });

        assertThat(ai.requests).hasSize(4);
        assertMatches(result, 10, DuplicateStatus.UNCHECKED, 5, "R5", "R6", "R7");
        assertMatches(result, 1000, DuplicateStatus.UNCHECKED, 999, "R1", "R2", "R3");
    }

    // ---- 도움 ----

    private static UploadCandidate typed(int rowNumber, CategoryType type, String date, long amount, String memo) {
        return new UploadCandidate(rowNumber, type, LocalDate.parse(date), amount, null, false, memo, null,
                List.of(), null);
    }

    /** 유형이 빈 후보. */
    private static UploadCandidate blank(int rowNumber, String date, long amount, String memo) {
        return typed(rowNumber, null, date, amount, memo);
    }

    private Statistics statistics() {
        return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
    }

    private long categoryId(long owner) {
        return jdbc.queryForObject(
                "SELECT id FROM categories WHERE user_id = ? AND type = 'EXPENSE' ORDER BY sort_order, id LIMIT 1",
                Long.class, owner);
    }

    private String categoryName(long owner) {
        return jdbc.queryForObject("SELECT name FROM categories WHERE id = ?", String.class, categoryId(owner));
    }

    private long ledger(String date, CategoryType type, long amount, String memo) {
        return ledgerOf(userId, date, type, amount, memo);
    }

    private long ledgerOf(long owner, String date, CategoryType type, long amount, String memo) {
        long category = jdbc.queryForObject(
                "SELECT id FROM categories WHERE user_id = ? AND type = ? ORDER BY sort_order, id LIMIT 1",
                Long.class, owner, type.name());
        return jdbc.queryForObject("""
                INSERT INTO ledgers (user_id, category_id, type, amount, ledger_date, memo, payment_method,
                    created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, '현금', now(), now()) RETURNING id
                """, Long.class, owner, category, type.name(), amount, LocalDate.parse(date), memo);
    }

    private static UploadCandidate candidate(int rowNumber, String date, long amount, String memo) {
        return new UploadCandidate(rowNumber, EXPENSE, LocalDate.parse(date), amount, null, false, memo, null,
                List.of(), null);
    }

    private static UploadCandidate withCategory(UploadCandidate source, Long categoryId) {
        return new UploadCandidate(source.rowNumber(), source.type(), source.ledgerDate(), source.amount(), categoryId,
                false, source.memo(), source.paymentMethod(), source.errors(), null);
    }

    /** 금액이 모두 다른 후보. 서로는 비슷하지 않다. */
    private static List<UploadCandidate> distinctAmounts(int count) {
        return IntStream.rangeClosed(1, count)
                .mapToObj(i -> candidate(i, "2026-12-10", i, "C" + i)).toList();
    }

    /** 행마다 내 거래 1건만 비슷한 후보. */
    private List<UploadCandidate> singlePairs(int count) {
        for (int i = 1; i <= count; i++) {
            ledger("2026-12-10", EXPENSE, i, "L" + i);
        }
        return distinctAmounts(count);
    }

    private UploadResult.Completed check(UploadCandidate... candidates) {
        return check(List.of(candidates));
    }

    private UploadResult.Completed check(List<UploadCandidate> candidates) {
        Optional<UploadResult.Completed> result = checker.check(candidates, checker.findPairs(userId, candidates),
                () -> true);
        assertThat(result).isPresent();
        return result.get();
    }

    private UploadResult.Completed unchecked(UploadCandidate... candidates) {
        List<UploadCandidate> list = List.of(candidates);
        return checker.markUnchecked(list, checker.findPairs(userId, list));
    }

    private static UploadCandidate row(UploadResult.Completed result, int rowNumber) {
        return result.candidates().stream().filter(c -> c.rowNumber() == rowNumber).findFirst().orElseThrow();
    }

    private static CandidateDuplicate duplicateOf(UploadResult.Completed result, int rowNumber) {
        CandidateDuplicate duplicate = row(result, rowNumber).duplicate();
        assertThat(duplicate).as("row %d의 duplicate", rowNumber).isNotNull();
        return duplicate;
    }

    private static void assertMatches(UploadResult.Completed result, int rowNumber, DuplicateStatus status,
                                      int matchCount, String... memos) {
        CandidateDuplicate duplicate = duplicateOf(result, rowNumber);
        assertThat(duplicate.status()).isEqualTo(status);
        assertThat(duplicate.matchCount()).isEqualTo(matchCount);
        assertThat(duplicate.matches()).extracting(DuplicateMatch::memo).containsExactly(memos);
    }

    private static DuplicateAnswer.PairAnswer answer(Integer pair, Boolean suspected, String reason) {
        return new DuplicateAnswer.PairAnswer(pair, suspected, reason);
    }

    private static List<DuplicateAnswer.PairAnswer> yes(AskedPair pair, String reason) {
        return List.of(answer(pair.no(), true, reason));
    }

    private static List<DuplicateAnswer.PairAnswer> no(AskedPair pair) {
        return List.of(answer(pair.no(), false, null));
    }

    record Side(String date, String type, long amount, String memo, String category, String paymentMethod) {

        static Side of(JsonNode node) {
            return new Side(text(node, "date"), text(node, "type"), node.path("amount").asLong(), text(node, "memo"),
                    text(node, "category"), text(node, "paymentMethod"));
        }

        private static String text(JsonNode node, String name) {
            JsonNode value = node.path(name);
            return value.isNull() || value.isMissingNode() ? null : value.asString();
        }
    }

    record AskedPair(int no, Side row, Side other) {

        static List<AskedPair> of(AiRequest<?> request) {
            List<AskedPair> pairs = new ArrayList<>();
            for (JsonNode node : JSON.readTree(request.userText()).path("pairs")) {
                pairs.add(new AskedPair(node.path("pair").asInt(), Side.of(node.path("row")),
                        Side.of(node.path("other"))));
            }
            return pairs;
        }
    }

    /** 요청을 저장하고, 테스트가 정한 대로 답하는 대역. 정하지 않으면 모든 쌍에 아니라고 답한다. */
    static final class FakeAiClient implements AiClient {

        final List<AiRequest<?>> requests = new CopyOnWriteArrayList<>();
        final List<Boolean> transactionActive = new CopyOnWriteArrayList<>();
        private Function<Integer, DuplicateAnswer> responder;

        void reset() {
            requests.clear();
            transactionActive.clear();
            judge((pair, call) -> no(pair));
        }

        /** 호출 번호(1부터)로 응답 전체를 정한다. */
        void respond(Function<Integer, DuplicateAnswer> response) {
            this.responder = response;
        }

        /** 쌍마다 답을 정한다. */
        void judge(BiFunction<AskedPair, Integer, List<DuplicateAnswer.PairAnswer>> judgement) {
            respond(call -> new DuplicateAnswer(pairsOfCall(call).stream()
                    .flatMap(pair -> judgement.apply(pair, call).stream()).toList()));
        }

        List<AskedPair> pairsOfCall(int call) {
            return AskedPair.of(requests.get(call - 1));
        }

        List<AskedPair> asked() {
            return requests.stream().flatMap(request -> AskedPair.of(request).stream()).toList();
        }

        @Override
        public <T> T call(AiRequest<T> request) {
            requests.add(request);
            transactionActive.add(TransactionSynchronizationManager.isActualTransactionActive());
            return request.resultType().cast(responder.apply(requests.size()));
        }
    }

    @TestConfiguration
    static class FakeAiConfig {

        @Bean
        @Primary
        FakeAiClient duplicateFakeAiClient() {
            return new FakeAiClient();
        }
    }
}
