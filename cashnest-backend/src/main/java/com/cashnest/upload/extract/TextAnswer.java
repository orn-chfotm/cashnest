package com.cashnest.upload.extract;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

/** 텍스트 AI 호출의 응답. 보낸 줄마다 거래인지와 값을 받는다. */
public record TextAnswer(List<Line> lines) {

    /**
     * 줄 하나의 판단.
     *
     * @param line 보낸 줄 번호
     * @param transaction 거래인지
     * @param type {@code INCOME}, {@code EXPENSE} 또는 null
     * @param category 카테고리 이름
     */
    // 속성 순서를 지정하지 않으면 알파벳순이 되어 모델이 line보다 amount를 먼저 답하고 값이 다른 줄로 밀린다
    @JsonPropertyOrder({"line", "transaction", "date", "amount", "type", "category", "memo", "paymentMethod"})
    public record Line(Integer line, Boolean transaction,
                       @Schema(nullable = true) String date,
                       // 문자열 스키마면 숫자가 아닌 글자가 섞여 와서 스키마만 정수로 보낸다. 다시 검사하도록 String으로 읽는다
                       @Schema(implementation = Long.class, nullable = true) String amount,
                       @Schema(nullable = true) String type,
                       @Schema(nullable = true) String category,
                       @Schema(nullable = true) String memo,
                       @Schema(nullable = true) String paymentMethod) {
    }
}
