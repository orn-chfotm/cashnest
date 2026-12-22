package com.cashnest.user.domain;

/** 회원 가입이 끝났을 때 발행하는 이벤트. 가입 후 처리(예: 기본 카테고리 복사)가 받는다. */
public record UserRegisteredEvent(Long userId) {
}
