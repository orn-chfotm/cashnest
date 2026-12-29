package com.cashnest.upload.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.cashnest.ai.client.AiRequest;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.category.domain.CategoryType;
import com.cashnest.upload.domain.UploadCandidate;
import com.cashnest.upload.file.ReceiptContent;
import com.cashnest.upload.file.SheetRow;
import com.cashnest.upload.file.SpreadsheetContent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/** 카테고리 이름을 내 카테고리로 바꾸는 규칙과 다른 양식의 카테고리 추천. */
class CategoryRecommendationTest extends ExtractorTestSupport {

    private static final String SYLLABLES = "가나다라마바사아자차카타파하";

    // ---- 이름으로 고르기 (사진·텍스트·다른 양식 공통) ----

    @Test
    void choosesTheFirstBySortOrderAmongSameNames() {
        addCategory(userId, EXPENSE, "중복이름", 200);
        long first = addCategory(userId, EXPENSE, "중복이름", 100);
        ai.receipt(new ReceiptAnswer("2026-12-01", "100", "EXPENSE", "중복이름", null, null));

        assertThat(receiptCandidate().categoryId()).isEqualTo(first);
        assertThat(receiptCandidate().categoryRecommended()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({"EXPENSE", "INCOME"})
    void choosesOnlyAmongTheSameType(CategoryType type) {
        long income = addCategory(userId, INCOME, "공통이름", 100);
        long expense = addCategory(userId, EXPENSE, "공통이름", 200);
        ai.receipt(new ReceiptAnswer("2026-12-01", "100", type.name(), "공통이름", null, null));

        assertThat(receiptCandidate().categoryId()).isEqualTo(type == INCOME ? income : expense);
    }

    @ParameterizedTest
    @CsvSource(nullValues = "null", value = {
            "EXPENSE, 없는이름", "EXPENSE, 남의것", "EXPENSE, 수입전용", "EXPENSE, 지출전용2",
            "EXPENSE, 지출", "EXPENSE, null", "null, 지출전용"})
    void dropsNamesThatAreNotExactlyMineForThatType(String type, String name) throws Exception {
        addCategory(userId, EXPENSE, "지출전용", 100);
        addCategory(userId, INCOME, "수입전용", 100);
        long otherId = signupAndGetId(uniqueEmail());
        addCategory(otherId, EXPENSE, "남의것", 100);
        ai.receipt(new ReceiptAnswer("2026-12-01", "100", type, name, null, null));

        UploadCandidate candidate = receiptCandidate();

        assertThat(candidate.categoryId()).isNull();
        assertThat(candidate.categoryRecommended()).isFalse();
        assertThat(candidate.errors()).isEmpty();
    }

    // ---- 다른 양식의 추천 ----

    @Test
    void asksMerchantNamesWithTypesInASecondCallAndAppliesByNumber() throws Exception {
        long categoryId = addCategoryWithRecognizableId(userId, EXPENSE, "편의점분류");
        long otherId = signupAndGetId(uniqueEmail());
        addCategory(otherId, EXPENSE, "남의카테고리", 100);
        ai.columns(typeColumns());
        // 가리면 두 이름이 같아진다. 많이 나온 쪽이 먼저다
        ai.category(request -> choose(request, 0, "편의점분류"));

        List<UploadCandidate> result = candidates(merchants(
                line("지출", "편의점 1호점"), line("지출", "편의점 2호점"), line("지출", "편의점 2호점")));

        assertThat(ai.requests).hasSize(2);
        AiRequest<?> request = ai.requests.get(1);
        assertThat(request.feature()).isEqualTo(AiFeature.UPLOAD_SCAN);
        assertThat(request.resultType()).isEqualTo(CategoryAnswer.class);
        assertThat(request.images()).isEmpty();
        assertThat(request.systemPrompt()).containsPattern("[가-힣]").contains("지시");
        assertThat(request.systemPrompt() + request.userText())
                .doesNotContain(email, String.valueOf(categoryId), "남의카테고리", "1호점", "2호점");
        // 날짜와 금액은 보내지 않는다
        assertThat(request.userText()).doesNotContain("2026", "1234", "9999");
        JsonNode body = body(request);
        assertThat(body.propertyNames()).containsExactlyInAnyOrder("categories", "merchants");
        assertThat(strings(body.get("categories").get("EXPENSE"))).contains("식비", "편의점분류");
        assertThat(body.get("merchants").size()).isEqualTo(2);
        for (JsonNode merchant : body.get("merchants")) {
            assertThat(merchant.propertyNames()).containsExactlyInAnyOrder("number", "type", "name");
            assertThat(merchant.get("type").asString()).isEqualTo("EXPENSE");
            assertThat(merchant.get("name").asString()).isEqualTo("편의점 9호점");
        }
        assertThat(body.get("merchants").get(0).get("number").asInt())
                .isNotEqualTo(body.get("merchants").get(1).get("number").asInt());
        assertThat(numericProperties(body)).containsOnly("number");
        assertThat(result).extracting(UploadCandidate::categoryId, UploadCandidate::categoryRecommended,
                UploadCandidate::memo).containsExactly(tuple(null, false, "편의점 1호점"),
                        tuple(categoryId, true, "편의점 2호점"), tuple(categoryId, true, "편의점 2호점"));
        assertThat(ai.transactionActive).containsExactly(false, false);
    }

    @Test
    void sameNameOfDifferentTypesIsAskedSeparately() {
        long expense = addCategory(userId, EXPENSE, "지출분류", 100);
        long income = addCategory(userId, INCOME, "수입분류", 100);
        ai.columns(typeColumns());
        ai.category(request -> {
            List<CategoryAnswer.Choice> choices = new ArrayList<>();
            body(request).get("merchants").forEach(merchant -> choices.add(new CategoryAnswer.Choice(
                    merchant.get("number").asInt(),
                    merchant.get("type").asString().equals("INCOME") ? "수입분류" : "지출분류")));
            return new CategoryAnswer(choices);
        });

        List<UploadCandidate> result = candidates(merchants(line("지출", "행복상점"), line("수입", "행복상점")));

        assertThat(result).extracting(UploadCandidate::categoryId).containsExactly(expense, income);
    }

    @Test
    void asksAtMostFortyNamesMostFrequentThenEarliest() {
        ai.columns(typeColumns());
        List<String[]> lines = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 45; i++) {
            names.add("가게" + SYLLABLES.charAt(i / 14) + SYLLABLES.charAt(i % 14));
            lines.add(line("지출", names.get(i)));
        }
        // 마지막 이름만 3번 나온다
        lines.add(line("지출", names.get(44)));
        lines.add(line("지출", names.get(44)));

        candidates(merchants(lines.toArray(String[][]::new)));

        assertThat(ai.requests).hasSize(2);
        List<String> expected = new ArrayList<>(names.subList(0, 39));
        expected.add(names.get(44));
        assertThat(askedNames(ai.requests.get(1))).containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void doesNotAskRowsWithoutATypeOrAMemo() {
        ai.columns(typeColumns());

        candidates(merchants(line("지출", "행복식당"), line("보류", "유형 없음"), line("지출", "")));

        assertThat(ai.requests).hasSize(2);
        assertThat(askedNames(ai.requests.get(1))).containsExactly("행복식당");
    }

    @Test
    void doesNotCallWhenThereIsNoNameToAsk() {
        ai.columns(typeColumns());

        List<UploadCandidate> result = candidates(merchants(line("보류", "유형 없음"), line("지출", "")));

        assertThat(ai.requests).hasSize(1);
        assertThat(result).hasSize(2).allMatch(c -> c.categoryId() == null && !c.categoryRecommended());
    }

    @Test
    void ignoresUnknownRepeatedAndEmptyChoices() {
        addCategory(userId, EXPENSE, "지출분류", 100);
        ai.columns(typeColumns());
        ai.category(request -> {
            List<Integer> numbers = new ArrayList<>();
            body(request).get("merchants").forEach(merchant -> numbers.add(merchant.get("number").asInt()));
            return new CategoryAnswer(Arrays.asList(null,
                    new CategoryAnswer.Choice(null, "지출분류"),
                    new CategoryAnswer.Choice(9999, "지출분류"),
                    new CategoryAnswer.Choice(numbers.get(0), "없는분류"),
                    new CategoryAnswer.Choice(numbers.get(1), "지출분류"),
                    new CategoryAnswer.Choice(numbers.get(1), "지출분류"),
                    new CategoryAnswer.Choice(numbers.get(2), null)));
        });

        List<UploadCandidate> result = candidates(merchants(line("지출", "가"), line("지출", "나"),
                line("지출", "다")));

        assertThat(ai.requests).hasSize(2);
        assertThat(result).hasSize(3).allMatch(
                c -> c.categoryId() == null && !c.categoryRecommended() && c.errors().isEmpty());
    }

    @Test
    void tellsToAnswerWithAListedNameAndDropsATypeCode() {
        ai.columns(typeColumns());
        ai.category(request -> choose(request, 0, "EXPENSE"));

        List<UploadCandidate> result = candidates(merchants(line("지출", "가")));

        assertThat(ai.requests.get(1).systemPrompt()).contains("""
                merchants의 가게마다 어울리는 카테고리를 골라 choices에 number와 category로 답한다.
                category는 EXPENSE나 INCOME이 아니라 categories의 그 type 목록 안에 있는 이름(예: 식비)을 그대로 쓴다.
                """);
        assertThat(result).singleElement().satisfies(c -> {
            assertThat(c.categoryId()).isNull();
            assertThat(c.categoryRecommended()).isFalse();
        });
    }

    @Test
    void nullChoiceListMeansNoRecommendation() {
        ai.columns(typeColumns());
        ai.category(request -> new CategoryAnswer(null));

        List<UploadCandidate> result = candidates(merchants(line("지출", "가")));

        assertThat(ai.requests).hasSize(2);
        assertThat(result).singleElement().satisfies(c -> assertThat(c.categoryId()).isNull());
    }

    // ---- 도움 ----

    private UploadCandidate receiptCandidate() {
        List<UploadCandidate> result = candidates(new ReceiptContent(new byte[]{1}));
        assertThat(result).hasSize(1);
        return result.get(0);
    }

    private static ColumnsAnswer typeColumns() {
        return new ColumnsAnswer(1, "A", "B", "C", "D", null, "TYPE_COLUMN", List.of("수입"), List.of("지출"), null,
                null, null);
    }

    private static String[] line(String type, String merchant) {
        return new String[]{"2026-12-01", "1234", type, merchant};
    }

    private static SpreadsheetContent merchants(String[]... lines) {
        List<SheetRow> rows = new ArrayList<>(List.of(sheetRow(1, "날짜", "금액", "구분", "가게")));
        for (String[] line : lines) {
            rows.add(sheetRow(rows.size() + 1, line));
        }
        return new SpreadsheetContent(rows);
    }

    private static List<String> askedNames(AiRequest<?> request) {
        List<String> names = new ArrayList<>();
        body(request).get("merchants").forEach(merchant -> names.add(merchant.get("name").asString()));
        return names;
    }

    /** {@code index}번째로 보낸 가게에만 카테고리를 추천한다. */
    private static CategoryAnswer choose(AiRequest<?> request, int index, String category) {
        int number = body(request).get("merchants").get(index).get("number").asInt();
        return new CategoryAnswer(List.of(new CategoryAnswer.Choice(number, category)));
    }
}
