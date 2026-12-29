package com.cashnest.upload.extract;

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
    public record Line(Integer line, Boolean transaction, String date, String amount, String type, String category,
                       String memo, String paymentMethod) {
    }
}
