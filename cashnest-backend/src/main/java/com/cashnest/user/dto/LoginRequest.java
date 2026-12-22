package com.cashnest.user.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Locale;

/** POST /api/auth/login의 요청 본문. */
public record LoginRequest(
        @Schema(description = "가입한 이메일. 앞뒤 공백을 지우고 소문자로 바꿔 비교한다.", example = "user@example.com")
        @NotBlank(message = "이메일을 입력해주세요.")
        @Size(max = 254, message = "이메일은 {max}자 이하로 입력해주세요.")
        String email,

        @Schema(example = "abcd1234!@#$")
        @NotBlank(message = "비밀번호를 입력해주세요.")
        @Size(max = 64, message = "비밀번호는 {max}자 이하로 입력해주세요.")
        String password
) {
    public LoginRequest {
        email = email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
