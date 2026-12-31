package com.cashnest.upload.extract;

import java.util.regex.Pattern;

/** AI에 보내거나 AI에게서 받은 글자를 다루는 규칙. */
final class AiText {

    private static final Pattern DIGIT = Pattern.compile("[0-9０-９]");

    private AiText() {
    }

    /** AI가 없는 값을 JSON null 대신 글자 {@code "null"}로 답하면 null로 바꾼다. 앞뒤 공백과 대소문자는 가리지 않는다. */
    static String nullIfNullText(String answer) {
        return answer != null && answer.strip().equalsIgnoreCase("null") ? null : answer;
    }

    /** 계좌·카드 번호와 금액이 나가지 않게 모든 숫자를 9로 바꾼다. */
    static String maskDigits(String value) {
        return DIGIT.matcher(value).replaceAll("9");
    }

    /** {@code maxLength}자로 자른다. 두 {@code char}로 된 글자는 반으로 나누지 않는다. */
    static String cut(String value, int maxLength) {
        if (value.length() <= maxLength) {
            return value;
        }
        int end = Character.isHighSurrogate(value.charAt(maxLength - 1)) ? maxLength - 1 : maxLength;
        return value.substring(0, end);
    }
}
