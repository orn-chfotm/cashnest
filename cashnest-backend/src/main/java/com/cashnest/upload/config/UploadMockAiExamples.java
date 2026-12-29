package com.cashnest.upload.config;

import com.cashnest.ai.client.mock.MockAiExample;
import com.cashnest.ai.domain.AiFeature;
import com.cashnest.upload.duplicate.DuplicateAnswer;
import com.cashnest.upload.extract.CategoryAnswer;
import com.cashnest.upload.extract.ColumnsAnswer;
import com.cashnest.upload.extract.ReceiptAnswer;
import com.cashnest.upload.extract.TextAnswer;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 모의 AI 구현이 업로드에 돌려주는 고정 예시(가상 값). 입력을 분석하지 않으며, 다른 양식의 열 뜻은 머리글 1행,
 * A=날짜, B=금액, C=가게 이름, 모두 지출이다.
 */
@Configuration(proxyBeanMethods = false)
public class UploadMockAiExamples {

    @Bean
    public MockAiExample uploadReceiptExample() {
        return new Example(new ReceiptAnswer("2026-12-01", "12000", "EXPENSE", "식비", "행복식당", "카드"));
    }

    @Bean
    public MockAiExample uploadTextExample() {
        return new Example(new TextAnswer(List.of(
                new TextAnswer.Line(1, true, "2026-12-01", "12000", "EXPENSE", "식비", "행복식당", "카드"),
                new TextAnswer.Line(2, true, "2026-12-02", "4500", "EXPENSE", "식비", "가상카페", null))));
    }

    @Bean
    public MockAiExample uploadColumnsExample() {
        return new Example(new ColumnsAnswer(1, "A", "B", null, "C", null, "ALL_EXPENSE", null, null, null, null,
                null));
    }

    @Bean
    public MockAiExample uploadCategoryExample() {
        return new Example(new CategoryAnswer(List.of(new CategoryAnswer.Choice(1, "식비"))));
    }

    @Bean
    public MockAiExample uploadDuplicateExample() {
        return new Example(new DuplicateAnswer(List.of(
                new DuplicateAnswer.PairAnswer(1, true, "날짜와 금액이 같은 거래입니다."))));
    }

    private record Example(Object result) implements MockAiExample {

        @Override
        public AiFeature feature() {
            return AiFeature.UPLOAD_SCAN;
        }
    }
}
