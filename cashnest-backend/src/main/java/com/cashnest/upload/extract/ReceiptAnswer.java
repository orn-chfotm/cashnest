package com.cashnest.upload.extract;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 영수증 사진 AI 호출의 응답. 형식이 틀린 값 하나로 전체가 실패하지 않게 모두 문자열로 받아 다시 검사한다.
 * 금액은 AI에 보내는 스키마에서만 정수다.
 *
 * @param type {@code INCOME}, {@code EXPENSE} 또는 null
 * @param category 카테고리 이름
 */
@JsonPropertyOrder({"date", "amount", "type", "category", "memo", "paymentMethod"})
public record ReceiptAnswer(@Schema(nullable = true) String date,
                            // 문자열 스키마면 숫자가 아닌 글자가 섞여 와서 스키마만 정수로 보낸다. 다시 검사하도록 String으로 읽는다
                            @Schema(implementation = Long.class, nullable = true) String amount,
                            @Schema(nullable = true) String type,
                            @Schema(nullable = true) String category,
                            @Schema(nullable = true) String memo,
                            @Schema(nullable = true) String paymentMethod) {
}
