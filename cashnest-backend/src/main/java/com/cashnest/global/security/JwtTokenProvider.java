package com.cashnest.global.security;

import java.time.Clock;
import java.util.Optional;
import org.springframework.security.core.Authentication;

// skeleton: signatures only, behavior comes in the implement step
public class JwtTokenProvider {

    public JwtTokenProvider(String secret, Clock clock) {
    }

    public String issueAccessToken(Long userId) {
        return "";
    }

    public Optional<Authentication> authenticate(String token) {
        return Optional.empty();
    }
}
