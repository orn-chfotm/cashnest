package com.cashnest.user.controller;

import com.cashnest.global.response.SuccessResponse;
import com.cashnest.user.dto.UserResponse;
import com.cashnest.user.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "사용자", description = "로그인한 사용자 정보 조회")
@SecurityRequirement(name = "cookieAuth")
@RestController
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @Operation(summary = "내 정보 조회", description = "로그인한 사용자의 id와 이메일을 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공")
    })
    @GetMapping("/api/users/me")
    public SuccessResponse<UserResponse> me(@AuthenticationPrincipal Long userId) {
        return SuccessResponse.of(userService.getMe(userId));
    }
}
