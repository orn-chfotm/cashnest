package com.cashnest.upload.extract;

/**
 * 영수증 사진 AI 호출의 응답. 형식이 틀린 값 하나로 전체가 실패하지 않게 모두 문자열로 받아 다시 검사한다.
 *
 * @param type {@code INCOME}, {@code EXPENSE} 또는 null
 * @param category 카테고리 이름
 */
public record ReceiptAnswer(String date, String amount, String type, String category, String memo,
                            String paymentMethod) {
}
