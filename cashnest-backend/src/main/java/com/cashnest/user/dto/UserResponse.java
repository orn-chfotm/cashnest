package com.cashnest.user.dto;

import com.cashnest.user.domain.User;
import io.swagger.v3.oas.annotations.media.Schema;

/** POST /api/auth/signup, GET /api/users/me의 사용자 응답. */
public record UserResponse(
        @Schema(example = "1")
        Long id,

        @Schema(example = "user@example.com")
        String email
) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail());
    }
}
