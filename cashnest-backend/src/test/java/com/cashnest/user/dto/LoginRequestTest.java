package com.cashnest.user.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import org.junit.jupiter.api.Test;

/** L3: 로그인 검증은 가입 규칙을 쓰지 않으며, 공백과 길이 제한만 검사한다. */
class LoginRequestTest {

    private static final String PASSWORD_REQUIRED = "비밀번호를 입력해주세요.";
    private static final String PASSWORD_LENGTH = "비밀번호는 64자 이하로 입력해주세요.";
    private static final String EMAIL_REQUIRED = "이메일을 입력해주세요.";
    private static final String EMAIL_LENGTH = "이메일은 254자 이하로 입력해주세요.";

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private List<String> messages(String email, String password, String property) {
        return validator.validate(new LoginRequest(email, password)).stream()
                .filter(v -> v.getPropertyPath().toString().equals(property))
                .map(ConstraintViolation::getMessage)
                .toList();
    }

    @Test
    void passwordLengthBoundaries64And65() {
        assertThat(messages("user@example.com", "a".repeat(64), "password")).isEmpty();
        assertThat(messages("user@example.com", "a".repeat(65), "password")).containsExactly(PASSWORD_LENGTH);
    }

    @Test
    void koreanPasswordOf64CharsIsAllowedAtLoginValidation() {
        assertThat(messages("user@example.com", "가".repeat(64), "password")).isEmpty();
        assertThat(messages("user@example.com", "가".repeat(65), "password")).containsExactly(PASSWORD_LENGTH);
    }

    @Test
    void passwordBlankAndNullAreRejectedButSignupRulesAreNotApplied() {
        assertThat(messages("user@example.com", null, "password")).containsExactly(PASSWORD_REQUIRED);
        assertThat(messages("user@example.com", "", "password")).containsExactly(PASSWORD_REQUIRED);
        assertThat(messages("user@example.com", "   ", "password")).containsExactly(PASSWORD_REQUIRED);
        assertThat(messages("user@example.com", "admin", "password")).isEmpty(); // 5자, 복잡도 규칙 없음
        assertThat(messages("user@example.com", "has space inside", "password")).isEmpty();
    }

    @Test
    void emailLengthBoundaries254And255() {
        assertThat(messages("a".repeat(254), "admin", "email")).isEmpty();
        assertThat(messages("a".repeat(255), "admin", "email")).containsExactly(EMAIL_LENGTH);
    }

    @Test
    void emailBlankAndNullAreRejected() {
        assertThat(messages(null, "admin", "email")).containsExactly(EMAIL_REQUIRED);
        assertThat(messages("", "admin", "email")).containsExactly(EMAIL_REQUIRED);
        assertThat(messages("   ", "admin", "email")).containsExactly(EMAIL_REQUIRED);
    }

    @Test
    void emailFormatIsNotChecked() {
        assertThat(messages("not-an-email", "admin", "email")).isEmpty();
        assertThat(messages("admin@cashnest.local", "admin", "email")).isEmpty();
    }

    @Test
    void emailIsTrimmedAndLowercased() {
        assertThat(new LoginRequest(" Admin@CashNest.Local ", "admin").email()).isEqualTo("admin@cashnest.local");
        assertThat(new LoginRequest(null, "admin").email()).isNull();
    }
}
