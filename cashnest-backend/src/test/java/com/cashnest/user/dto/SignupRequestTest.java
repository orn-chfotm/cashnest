package com.cashnest.user.dto;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** S2, S3, S4 boundary values. */
class SignupRequestTest {

    private static final String VALID_PASSWORD = "Abcd1234!@#$";
    private static final String VALID_EMAIL = "user@example.com";

    private static final String PASSWORD_REQUIRED = "비밀번호를 입력해주세요.";
    private static final String PASSWORD_LENGTH = "비밀번호는 12자 이상 16자 이하로 입력해주세요.";
    private static final String PASSWORD_PATTERN = "비밀번호는 영문, 숫자, 특수문자를 각각 1개 이상 포함하고 공백·한글 없이 입력해주세요.";
    private static final String EMAIL_REQUIRED = "이메일을 입력해주세요.";
    private static final String EMAIL_FORMAT = "이메일 형식이 올바르지 않습니다.";
    private static final String EMAIL_LENGTH = "이메일은 254자 이하로 입력해주세요.";

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    private List<String> passwordMessages(String password) {
        return messages(new SignupRequest(VALID_EMAIL, password), "password");
    }

    private List<String> emailMessages(String email) {
        return messages(new SignupRequest(email, VALID_PASSWORD), "email");
    }

    private List<String> messages(SignupRequest request, String property) {
        Set<ConstraintViolation<SignupRequest>> violations = validator.validate(request);
        return violations.stream()
                .filter(v -> v.getPropertyPath().toString().equals(property))
                .map(ConstraintViolation::getMessage)
                .toList();
    }

    /** A valid e-mail of exactly {@code length} characters: 64-char local part and dot-separated domain labels of at most 63. */
    private static String emailOfLength(int length) {
        StringBuilder domain = new StringBuilder();
        int remaining = length - 65;
        while (remaining > 0) {
            int label = Math.min(63, remaining);
            if (domain.length() > 0) {
                domain.append('.');
                remaining--;
                label = Math.min(63, remaining);
            }
            domain.append("b".repeat(label));
            remaining -= label;
        }
        String email = "a".repeat(64) + "@" + domain;
        assertThat(email).hasSize(length);
        return email;
    }

    @Test
    void validRequestHasNoViolations() {
        assertThat(validator.validate(new SignupRequest(VALID_EMAIL, VALID_PASSWORD))).isEmpty();
    }

    @Test
    void passwordLengthBoundaries11And12And16And17() {
        assertThat(passwordMessages("Abcd1234!@#")).containsExactly(PASSWORD_LENGTH); // 11
        assertThat(passwordMessages("Abcd1234!@#$")).isEmpty(); // 12
        assertThat(passwordMessages("Abcd1234!@#$wxyz")).isEmpty(); // 16
        assertThat(passwordMessages("Abcd1234!@#$wxyzv")).containsExactly(PASSWORD_LENGTH); // 17
    }

    @Test
    void passwordMissingLetterDigitOrSpecialIsRejected() {
        assertThat(passwordMessages("12345678!@#$")).containsExactly(PASSWORD_PATTERN); // no letter
        assertThat(passwordMessages("Abcdefgh!@#$")).containsExactly(PASSWORD_PATTERN); // no digit
        assertThat(passwordMessages("Abcd12345678")).containsExactly(PASSWORD_PATTERN); // no special
    }

    @Test
    void passwordWithSpaceOrHangulIsRejected() {
        assertThat(passwordMessages("Abcd 234!@#$")).containsExactly(PASSWORD_PATTERN); // 12 chars with space
        assertThat(passwordMessages("Abcd1234!@가나")).containsExactly(PASSWORD_PATTERN); // 12 chars with Hangul
        assertThat(passwordMessages("Abcd1234!@\t$")).containsExactly(PASSWORD_PATTERN); // 12 chars with tab
    }

    @Test
    void passwordOnlyAsciiPrintableBoundaryCharactersAreAccepted() {
        assertThat(passwordMessages("Aa1!~~~~~~~~")).isEmpty(); // '!' (0x21) and '~' (0x7E)
        assertThat(passwordMessages("Aa1!\u007f~~~~~~~")).containsExactly(PASSWORD_PATTERN); // DEL (0x7F)
    }

    @Test
    void shortPasswordWithoutSpecialViolatesEachConstraintOnce() {
        assertThat(passwordMessages("short")).containsExactlyInAnyOrder(PASSWORD_LENGTH, PASSWORD_PATTERN);
    }

    @Test
    void blankAndNullPasswordAreRejected() {
        assertThat(passwordMessages(null)).containsExactly(PASSWORD_REQUIRED);
        assertThat(passwordMessages("")).contains(PASSWORD_REQUIRED);
        assertThat(passwordMessages("            ")).contains(PASSWORD_REQUIRED);
    }

    @Test
    void emailBlankAndNullAreRejectedWithRequiredMessage() {
        assertThat(emailMessages(null)).containsExactly(EMAIL_REQUIRED);
        assertThat(emailMessages("")).containsExactly(EMAIL_REQUIRED);
        assertThat(emailMessages("   ")).contains(EMAIL_REQUIRED);
    }

    @Test
    void emailWithoutValidFormatIsRejected() {
        assertThat(emailMessages("plainaddress")).containsExactly(EMAIL_FORMAT);
        assertThat(emailMessages("user@")).containsExactly(EMAIL_FORMAT);
        assertThat(emailMessages("user@example.com")).isEmpty();
    }

    @Test
    void emailLengthBoundaries254And255() {
        assertThat(emailMessages(emailOfLength(254))).isEmpty();
        assertThat(emailMessages(emailOfLength(255))).containsExactly(EMAIL_LENGTH);
    }

    @Test
    void emailIsTrimmedAndLowercased() {
        assertThat(new SignupRequest(" User@Example.com ", VALID_PASSWORD).email()).isEqualTo("user@example.com");
        assertThat(new SignupRequest("\tUSER@EXAMPLE.COM\n", VALID_PASSWORD).email()).isEqualTo("user@example.com");
    }

    @Test
    void nullEmailStaysNullAfterNormalization() {
        assertThat(new SignupRequest(null, VALID_PASSWORD).email()).isNull();
    }

    @Test
    void passwordIsNeverChangedByNormalization() {
        assertThat(new SignupRequest(VALID_EMAIL, " Abcd1234!@#$ ").password()).isEqualTo(" Abcd1234!@#$ ");
    }
}
