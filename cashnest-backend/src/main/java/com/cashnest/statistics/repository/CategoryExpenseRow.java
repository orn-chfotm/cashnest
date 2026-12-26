package com.cashnest.statistics.repository;

/** 카테고리 하나의 기준일 전·후 지출 합계. 기준일 전은 previousAmount, 기준일 이후는 currentAmount다. */
public record CategoryExpenseRow(
        long categoryId, String categoryName, String color, String icon, long currentAmount, long previousAmount) {
}
