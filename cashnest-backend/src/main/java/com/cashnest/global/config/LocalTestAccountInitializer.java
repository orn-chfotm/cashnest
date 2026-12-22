package com.cashnest.global.config;

import com.cashnest.user.repository.UserRepository;
import com.cashnest.user.service.UserService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** local 프로파일에서만 시작할 때 테스트 계정(admin@cashnest.local)이 없으면 만든다. */
@Component
@Profile("local")
public class LocalTestAccountInitializer implements ApplicationRunner {

    private static final String EMAIL = "admin@cashnest.local";
    private static final String PASSWORD = "admin";

    private final UserRepository userRepository;
    private final UserService userService;

    public LocalTestAccountInitializer(UserRepository userRepository, UserService userService) {
        this.userRepository = userRepository;
        this.userService = userService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!userRepository.existsByEmail(EMAIL)) {
            userService.register(EMAIL, PASSWORD);
        }
    }
}
