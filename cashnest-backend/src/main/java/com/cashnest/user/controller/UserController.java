package com.cashnest.user.controller;

import com.cashnest.global.response.SuccessResponse;
import com.cashnest.user.dto.UserResponse;
import com.cashnest.user.service.UserService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/api/users/me")
    public SuccessResponse<UserResponse> me(@AuthenticationPrincipal Long userId) {
        return SuccessResponse.of(userService.getMe(userId));
    }
}
