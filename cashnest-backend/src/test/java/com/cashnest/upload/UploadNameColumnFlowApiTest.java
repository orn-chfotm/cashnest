package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.ai.client.AiRequest;
import com.cashnest.upload.duplicate.DuplicateAnswer;
import com.cashnest.upload.extract.CategoryAnswer;
import com.cashnest.upload.extract.ColumnsAnswer;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;

/**
 * AI가 이름 열을 메모나 결제수단으로 답해도 그 값이 후보와 뒤이은 AI 요청에 들어가지 않는다. {@code 거래일,금액}은 BE가
 * 머리글을 확정하고, {@code 일자,실결제금액}은 확정하지 못한다. 모든 값은 가상이다.
 */
class UploadNameColumnFlowApiTest extends UploadFlowTestSupport {

    @ParameterizedTest
    @CsvSource({"거래일,금액", "일자,실결제금액"})
    void keepsTheNameColumnOutOfTheMemoAndTheLaterRequests(String date, String amount) throws Exception {
        ai.columns = answer("C", null);

        JsonNode candidates = processed(date, amount);

        assertThat(candidates.size()).isEqualTo(2);
        // string()은 null과 필드 누락을 구별하지 않아 JSON 노드를 직접 본다
        candidates.forEach(candidate -> assertThat(candidate.path("memo").isNull()).isTrue());
        assertThat(ai.requests).noneMatch(request -> request.resultType() == CategoryAnswer.class);
        assertDuplicateRequestWithoutNames();
    }

    @ParameterizedTest
    @CsvSource({"거래일,금액", "일자,실결제금액"})
    void keepsTheNameColumnOutOfThePaymentMethodAndTheDuplicateRequest(String date, String amount) throws Exception {
        // 메모는 대역의 기본 답(C)과 다른 D라서, D의 값이 남으면 이 답이 쓰인 것이다
        ai.columns = answer("D", "C");

        JsonNode candidates = processed(date + "," + amount + ",예금주,거래점\n"
                + "2026-12-01,12000,김가상,행복식당\n2026-12-01,12000,박가상1234,달빛카페\n");

        assertThat(candidates.size()).isEqualTo(2);
        assertThat(candidates).extracting(candidate -> string(candidate, "memo"))
                .containsExactly("행복식당", "달빛카페");
        candidates.forEach(candidate -> assertThat(candidate.path("paymentMethod").isNull()).isTrue());
        assertDuplicateRequestWithoutNames();
    }

    /** 날짜, 금액, 이름 열만 있는 파일의 후보를 받는다. */
    private JsonNode processed(String date, String amount) throws Exception {
        return processed(date + "," + amount + ",예금주\n"
                + "2026-12-01,12000,김가상\n2026-12-01,12000,박가상1234\n");
    }

    /** 내 거래와 날짜·금액이 같은 행이 있는 파일을 올려 READY의 후보를 받는다. */
    private JsonNode processed(String csv) throws Exception {
        Member member = newMember();
        insertLedger(member, 12000, "가상 기존 거래");
        long uploadId = accepted(member, "bank.csv", utf8(csv)).path("id").asLong();
        return readyDetail(member, uploadId).path("candidates");
    }

    // 열 질문의 가림은 이 테스트의 대상이 아니라서 중복 확인 요청만 본다
    private void assertDuplicateRequestWithoutNames() {
        List<String> inputs = ai.requests.stream()
                .filter(request -> request.resultType() == DuplicateAnswer.class)
                .map(AiRequest::userText)
                .toList();
        assertThat(inputs).isNotEmpty().allSatisfy(input -> assertThat(input).doesNotContain("김가상", "박가상"));
    }

    private static ColumnsAnswer answer(String memo, String paymentMethod) {
        return new ColumnsAnswer(1, "A", "B", null, memo, paymentMethod, "ALL_EXPENSE", null, null, null, null, null);
    }
}
