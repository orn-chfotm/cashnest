package com.cashnest.ledger.repository;

/** LIKE patterns that search the user's text literally: ! is the escape character, so ! % _ lose their meaning. */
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
