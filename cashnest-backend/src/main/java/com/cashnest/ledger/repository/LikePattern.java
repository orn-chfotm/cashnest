package com.cashnest.ledger.repository;

/** 사용자가 입력한 텍스트를 그대로 검색하는 LIKE 패턴. !가 escape 문자이므로 ! % _ 는 특별한 뜻을 잃는다. */
final class LikePattern {

    static final char ESCAPE = '!';

    private LikePattern() {
    }

    static String contains(String text) {
        return "%" + escape(text) + "%";
    }

    static String startsWith(String text) {
        return escape(text) + "%";
    }

    private static String escape(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
