package com.cashnest.upload.extract;

import java.util.List;

/** 다른 양식의 카테고리 추천 AI 호출의 응답. */
public record CategoryAnswer(List<Choice> choices) {

    /**
     * 가게 이름 하나의 추천.
     *
     * @param number 보낸 가게의 번호
     * @param category 카테고리 이름
     */
    public record Choice(Integer number, String category) {
    }
}
