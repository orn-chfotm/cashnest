package com.cashnest.category.domain;

/** 카테고리 수정 내용(이름·색상·아이콘). 유형은 바꿀 수 없어 담지 않는다. */
public record CategoryUpdate(String name, String color, CategoryIcon icon) {
}
