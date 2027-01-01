package com.cashnest.upload.duplicate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.api.Assertions.assertTimeout;

import com.cashnest.category.domain.CategoryType;
import com.cashnest.support.ApiTestSupport;
import com.cashnest.upload.domain.CandidateDuplicate;
import com.cashnest.upload.domain.DuplicateCheck;
import com.cashnest.upload.domain.DuplicateMatch;
import com.cashnest.upload.domain.DuplicateSource;
import com.cashnest.upload.domain.DuplicateStatus;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.service.UploadResult;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;

/** 날짜·금액·메모가 같은 거래를 BE가 AI에 묻지 않고 직접 표시하는 동작. 업로드 처리 규칙 8, 필수 테스트 17·18. */
@Import(DuplicateCheckerTest.FakeAiConfig.class)
class SameLedgerMarkTest extends ApiTestSupport {

    private static final String REASON = "날짜, 금액, 메모가 같은 거래가 있습니다.";
    private static final CategoryType EXPENSE = CategoryType.EXPENSE;
    private static final CategoryType INCOME = CategoryType.INCOME;

    @Autowired
    private DuplicateChecker checker;

    @Autowired
    private DuplicateCheckerTest.FakeAiClient ai;

    private long userId;

    @BeforeEach
    void setUpMember() throws Exception {
        ai.reset();
        userId = signupAndGetId(uniqueEmail());
    }

    // ---- 메모 비교 ----

    @Test
    void sameDateAmountAndMemoAsMyLedgerIsSuspectedWithoutAskingAi() {
        ledger("2026-12-10", EXPENSE, 1000, "가상식당");

        UploadResult.Completed result = run(candidate(1, "2026-12-10", 1000, "가상식당"));

        assertThat(ai.requests).isEmpty();
        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.NOT_NEEDED);
        CandidateDuplicate duplicate = duplicateOf(result, 1);
        assertThat(duplicate.status()).isEqualTo(DuplicateStatus.SUSPECTED);
        assertThat(duplicate.reason()).isEqualTo(REASON);
        assertThat(duplicate.matchCount()).isEqualTo(1);
        assertThat(duplicate.matches()).extracting(DuplicateMatch::source, DuplicateMatch::memo,
                        DuplicateMatch::ledgerDate, DuplicateMatch::amount)
                .containsExactly(tuple(DuplicateSource.LEDGER, "가상식당", LocalDate.of(2026, 12, 10), 1000L));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', ignoreLeadingAndTrailingWhitespace = false, value = {
        "가상식당|  가상식당  ",
        "  가상식당|가상식당",
        "\t가상 식당　|가상 식당",
    })
    void surroundingBlanksOfMemoAreIgnored(String ledgerMemo, String candidateMemo) {
        ledger("2026-12-10", EXPENSE, 1000, ledgerMemo);

        UploadResult.Completed result = run(candidate(1, "2026-12-10", 1000, candidateMemo));

        assertThat(ai.requests).isEmpty();
        assertSame(result, 1, 1, ledgerMemo);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "NULL", value = {
        "Cafe A|cafe a",
        "가상 식당|가상식당",
        "가상 식당|가상  식당",
        "승인 1234|승인 5678",
        "가상식당|NULL",
        "NULL|가상식당",
        "NULL|NULL",
        "'   '|'   '",
        "''|''",
        "가상식당|'   '",
    })
    void differentOrBlankMemoIsAskedToAi(String ledgerMemo, String candidateMemo) {
        ledger("2026-12-10", EXPENSE, 1000, ledgerMemo);

        UploadResult.Completed result = run(candidate(1, "2026-12-10", 1000, candidateMemo));

        assertThat(ai.asked()).hasSize(1);
        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.DONE);
        assertThat(row(result, 1).duplicate()).isNull();
    }

    @ParameterizedTest
    @CsvSource({"2026-12-09", "2026-12-11"})
    void sameMemoOneDayApartIsAskedToAi(String ledgerDate) {
        ledger(ledgerDate, EXPENSE, 1000, "가상식당");

        run(candidate(1, "2026-12-10", 1000, "가상식당"));

        assertThat(ai.asked()).hasSize(1);
    }

    @Test
    void memosThatDifferOnlyAfter200CharactersAreNotTheSame() {
        String head = "가".repeat(200);

        UploadResult.Completed result = run(candidate(1, "2026-12-10", 1000, head + "나"),
                candidate(2, "2026-12-10", 1000, head + "다"));

        assertThat(ai.asked()).hasSize(1);
        assertThat(row(result, 2).duplicate()).isNull();
    }

    @Test
    void paymentMethodAndCategoryAreNotCompared() {
        ledger("2026-12-10", EXPENSE, 1000, "가상식당");

        UploadResult.Completed result = run(new UploadCandidate(1, EXPENSE, LocalDate.of(2026, 12, 10), 1000L, null,
                false, "가상식당", "카드", List.of(), null));

        assertThat(ai.requests).isEmpty();
        assertSame(result, 1, 1, "가상식당");
    }

    @Test
    void otherMembersSameLedgerIsNotMarked() throws Exception {
        ledgerOf(signupAndGetId(uniqueEmail()), "2026-12-10", EXPENSE, 1000, "가상식당");

        UploadResult.Completed result = run(candidate(1, "2026-12-10", 1000, "가상식당"));

        assertThat(row(result, 1).duplicate()).isNull();
        assertThat(ai.requests).isEmpty();
    }

    // ---- 유형 ----

    @Test
    void differentTypesAreNotCompared() {
        ledger("2026-12-10", INCOME, 1000, "가상식당");

        UploadResult.Completed result = run(candidate(1, "2026-12-10", 1000, "가상식당"),
                typed(2, INCOME, "2026-12-10", 2000, "가상 거래"), candidate(3, "2026-12-10", 2000, "가상 거래"));

        assertThat(result.candidates()).extracting(UploadCandidate::duplicate).containsOnlyNulls();
        assertThat(ai.requests).isEmpty();
    }

    @Test
    void blankTypeOnEitherSideIsMarkedDirectly() {
        ledger("2026-12-10", EXPENSE, 1000, "지출");
        ledger("2026-12-10", INCOME, 2000, "수입");

        UploadResult.Completed result = run(
                typed(1, null, "2026-12-10", 1000, "지출"), typed(2, null, "2026-12-10", 2000, "수입"),
                typed(3, null, "2026-12-10", 3000, "앞 행만 빈 유형"), candidate(4, "2026-12-10", 3000, "앞 행만 빈 유형"),
                candidate(5, "2026-12-10", 4000, "뒤 행만 빈 유형"), typed(6, null, "2026-12-10", 4000, "뒤 행만 빈 유형"),
                typed(7, null, "2026-12-10", 5000, "둘 다 빈 유형"), typed(8, null, "2026-12-10", 5000, "둘 다 빈 유형"));

        assertThat(ai.requests).isEmpty();
        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.NOT_NEEDED);
        assertSame(result, 1, 1, "지출");
        assertSame(result, 2, 1, "수입");
        assertSame(result, 4, 1, "앞 행만 빈 유형");
        assertSame(result, 6, 1, "뒤 행만 빈 유형");
        assertSame(result, 8, 1, "둘 다 빈 유형");
        assertThat(List.of(row(result, 3), row(result, 5), row(result, 7)))
                .extracting(UploadCandidate::duplicate).containsOnlyNulls();
    }

    // ---- 상대와 수 ----

    @Test
    void onlyTheLaterOfTwoSameRowsIsMarked() {
        UploadResult.Completed result = run(candidate(2, "2026-12-10", 1000, "가상식당"),
                candidate(3, "2026-12-10", 1000, "가상식당"));

        assertThat(ai.requests).isEmpty();
        assertThat(row(result, 2).duplicate()).isNull();
        assertSame(result, 3, 1, "가상식당");
        assertThat(duplicateOf(result, 3).matches())
                .extracting(DuplicateMatch::source, DuplicateMatch::rowNumber)
                .containsExactly(tuple(DuplicateSource.FILE, 2));
    }

    @Test
    void myLedgerComesBeforeTheEarlierRow() {
        UploadCandidate first = candidate(2, "2026-12-10", 1000, "가상식당");
        ledger("2026-12-10", EXPENSE, 1000, "가상식당");

        UploadResult.Completed result = run(first, candidate(3, "2026-12-10", 1000, "가상식당"));

        assertThat(duplicateOf(result, 3).matchCount()).isEqualTo(2);
        assertThat(duplicateOf(result, 3).matches()).extracting(DuplicateMatch::source)
                .containsExactly(DuplicateSource.LEDGER, DuplicateSource.FILE);
    }

    @Test
    void fourSameTransactionsKeepThreeMatchesAndCountFour() {
        for (int i = 0; i < 4; i++) {
            ledger("2026-12-10", EXPENSE, 1000, "가상식당" + " ".repeat(i));
        }

        UploadResult.Completed result = run(candidate(1, "2026-12-10", 1000, "가상식당"));

        assertSame(result, 1, 4, "가상식당", "가상식당 ", "가상식당  ");
    }

    @Test
    void theFortyFourthCounterpartOfTheDayIsStillFound() {
        for (int i = 1; i <= 43; i++) {
            ledger("2026-12-10", EXPENSE, 1000, "L" + i);
        }
        ledger("2026-12-10", EXPENSE, 1000, "가상식당");

        UploadResult.Completed result = run(candidate(1, "2026-12-10", 1000, "가상식당"));

        assertThat(ai.requests).isEmpty();
        assertSame(result, 1, 1, "가상식당");
    }

    @Test
    void otherSimilarTransactionsOfAMarkedRowAreNeitherAskedNorShown() {
        ledger("2026-12-10", EXPENSE, 1000, "다른 메모");
        ledger("2026-12-09", EXPENSE, 1000, "가상식당");
        ledger("2026-12-10", EXPENSE, 1000, "가상식당");

        UploadResult.Completed result = run(candidate(1, "2026-12-10", 1000, "가상식당"));

        assertThat(ai.requests).isEmpty();
        assertSame(result, 1, 1, "가상식당");
        assertThat(duplicateOf(result, 1).matches()).extracting(DuplicateMatch::ledgerDate)
                .containsExactly(LocalDate.of(2026, 12, 10));
    }

    // ---- 40쌍과 상태 ----

    @Test
    void markedRowsDoNotUseTheFortyPairs() {
        List<UploadCandidate> candidates = new ArrayList<>();
        ledger("2026-12-10", EXPENSE, 900_000, "가상식당");
        ledger("2026-12-10", EXPENSE, 900_000, "다른 메모");
        for (int row = 1; row <= 5; row++) {
            candidates.add(candidate(row, "2026-12-10", 900_000, "가상식당"));
        }
        for (int i = 1; i <= 41; i++) {
            ledger("2026-12-10", EXPENSE, i, "L" + i);
            candidates.add(candidate(5 + i, "2026-12-10", i, "C" + i));
        }

        UploadResult.Completed result = run(candidates);

        assertThat(ai.asked()).extracting(pair -> pair.row().memo())
                .containsExactlyElementsOf(IntStream.rangeClosed(1, 40).mapToObj(i -> "C" + i).toList());
        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.DONE);
        for (int row = 1; row <= 5; row++) {
            assertThat(duplicateOf(result, row).status()).isEqualTo(DuplicateStatus.SUSPECTED);
            assertThat(duplicateOf(result, row).reason()).isEqualTo(REASON);
        }
        assertThat(duplicateOf(result, 46).status()).isEqualTo(DuplicateStatus.UNCHECKED);
    }

    @Test
    void rowAfterTheFortyPairsIsStillMarked() {
        List<UploadCandidate> candidates = new ArrayList<>();
        for (int i = 1; i <= 40; i++) {
            ledger("2026-12-10", EXPENSE, i, "L" + i);
            candidates.add(candidate(i, "2026-12-10", i, "C" + i));
        }
        ledger("2026-12-10", EXPENSE, 900_000, "가상식당");
        candidates.add(candidate(41, "2026-12-10", 900_000, "가상식당"));

        UploadResult.Completed result = run(candidates);

        assertThat(ai.asked()).hasSize(40);
        assertSame(result, 41, 1, "가상식당");
    }

    @Test
    void markedRowIsStillACounterpartOfLaterRows() {
        ledger("2026-12-10", EXPENSE, 1000, "가상식당");

        run(candidate(1, "2026-12-10", 1000, "가상식당"), candidate(2, "2026-12-11", 1000, "다른 가게"));

        // 내 거래가 먼저이고 파일 행이 다음이다. 결제수단은 내 거래(현금)와 파일 행(없음)을 구분한다
        assertThat(ai.asked()).extracting(pair -> pair.row().memo(), pair -> pair.other().date(),
                        pair -> pair.other().memo(), pair -> pair.other().paymentMethod())
                .containsExactly(tuple("다른 가게", "2026-12-10", "가상식당", "현금"),
                        tuple("다른 가게", "2026-12-10", "가상식당", null));
    }

    @Test
    void failedCallKeepsTheMarkedRowsAndLeavesTheRestUnchecked() {
        ledger("2026-12-10", EXPENSE, 900_000, "가상식당");
        List<UploadCandidate> candidates = new ArrayList<>();
        candidates.add(candidate(1, "2026-12-10", 900_000, "가상식당"));
        for (int i = 1; i <= 11; i++) {
            ledger("2026-12-10", EXPENSE, i, "L" + i);
            candidates.add(candidate(1 + i, "2026-12-10", i, "C" + i));
        }
        candidates.add(candidate(13, "2026-12-10", 800_000, "혼자"));
        ai.judge((pair, call) -> {
            if (call == 2) {
                throw new com.cashnest.ai.client.AiCallException(com.cashnest.ai.client.AiFailureType.TIMEOUT);
            }
            return List.of(new DuplicateAnswer.PairAnswer(pair.no(), true, "AI 이유"));
        });

        UploadResult.Completed result = run(candidates);

        assertThat(ai.requests).hasSize(2);
        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.FAILED);
        assertSame(result, 1, 1, "가상식당");
        assertThat(result.candidates().subList(1, 12)).extracting(c -> c.duplicate().status())
                .containsOnly(DuplicateStatus.UNCHECKED);
        assertThat(row(result, 13).duplicate()).isNull();
    }

    // ---- 규모 ----

    @Test
    void thousandIdenticalRowsFinishInTimeWithoutAi() {
        List<UploadCandidate> candidates = IntStream.rangeClosed(1, 1000)
                .mapToObj(i -> candidate(i, "2026-12-10", 1000, "가상식당")).toList();

        UploadResult.Completed result = assertTimeout(Duration.ofSeconds(10), () -> run(candidates));

        assertThat(ai.requests).isEmpty();
        assertThat(result.duplicateCheck()).isEqualTo(DuplicateCheck.NOT_NEEDED);
        assertThat(row(result, 1).duplicate()).isNull();
        assertSame(result, 1000, 999, "가상식당", "가상식당", "가상식당");
        assertThat(duplicateOf(result, 1000).matches()).extracting(DuplicateMatch::rowNumber)
                .containsExactly(1, 2, 3);
    }

    // ---- 도움 ----

    private UploadResult.Completed run(UploadCandidate... candidates) {
        return run(List.of(candidates));
    }

    // 접수와 처리에서 부르는 것과 같은 순서다
    private UploadResult.Completed run(List<UploadCandidate> candidates) {
        DuplicatePairs pairs = checker.findPairs(userId, candidates);
        return pairs.isEmpty()
                ? checker.notNeeded(candidates, pairs)
                : checker.check(candidates, pairs, () -> true).orElseThrow();
    }

    private static UploadCandidate candidate(int rowNumber, String date, long amount, String memo) {
        return typed(rowNumber, EXPENSE, date, amount, memo);
    }

    private static UploadCandidate typed(int rowNumber, CategoryType type, String date, long amount, String memo) {
        return new UploadCandidate(rowNumber, type, LocalDate.parse(date), amount, null, false, memo, null,
                List.of(), null);
    }

    private void ledger(String date, CategoryType type, long amount, String memo) {
        ledgerOf(userId, date, type, amount, memo);
    }

    private void ledgerOf(long owner, String date, CategoryType type, long amount, String memo) {
        long category = jdbc.queryForObject(
                "SELECT id FROM categories WHERE user_id = ? AND type = ? ORDER BY sort_order, id LIMIT 1",
                Long.class, owner, type.name());
        jdbc.update("""
                INSERT INTO ledgers (user_id, category_id, type, amount, ledger_date, memo, payment_method,
                    created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, '현금', now(), now())
                """, owner, category, type.name(), amount, LocalDate.parse(date), memo);
    }

    private static UploadCandidate row(UploadResult.Completed result, int rowNumber) {
        return result.candidates().stream().filter(c -> c.rowNumber() == rowNumber).findFirst().orElseThrow();
    }

    private static CandidateDuplicate duplicateOf(UploadResult.Completed result, int rowNumber) {
        CandidateDuplicate duplicate = row(result, rowNumber).duplicate();
        assertThat(duplicate).as("row %d의 duplicate", rowNumber).isNotNull();
        return duplicate;
    }

    private static void assertSame(UploadResult.Completed result, int rowNumber, int matchCount, String... memos) {
        CandidateDuplicate duplicate = duplicateOf(result, rowNumber);
        assertThat(duplicate.status()).isEqualTo(DuplicateStatus.SUSPECTED);
        assertThat(duplicate.reason()).isEqualTo(REASON);
        assertThat(duplicate.matchCount()).isEqualTo(matchCount);
        assertThat(duplicate.matches()).extracting(DuplicateMatch::memo).containsExactly(memos);
    }
}
