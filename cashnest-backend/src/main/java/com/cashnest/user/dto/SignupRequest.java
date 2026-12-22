package com.cashnest.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;

/** POST /api/auth/signup의 요청 본문. */
public record SignupRequest(
        @Schema(description = "로그인에 쓸 이메일. 앞뒤 공백을 지우고 소문자로 바꿔 저장한다.", example = "user@example.com")
        @NotBlank(message = "이메일을 입력해주세요.")
        @Email(message = "이메일 형식이 올바르지 않습니다.")
        @Size(max = 254, message = "이메일은 {max}자 이하로 입력해주세요.")
        String email,

        @Schema(example = "abcd1234!@#$")
        @NotBlank(message = "비밀번호를 입력해주세요.")
        @Size(min = 12, max = 16, message = "비밀번호는 {min}자 이상 {max}자 이하로 입력해주세요.")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*[0-9])(?=.*[^A-Za-z0-9])[!-~]+$",
                message = "비밀번호는 영문, 숫자, 특수문자를 각각 1개 이상 포함하고 공백·한글 없이 입력해주세요.")
        String password
) {
    public SignupRequest {
        email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
