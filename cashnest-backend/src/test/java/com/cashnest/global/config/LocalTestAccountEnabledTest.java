package com.cashnest.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

/**
 * Architecture section 8, required tests 2 and 3. The database is Testcontainers (from ApiTestSupport),
 * so the test does not depend on the .env import of the local profile.
 */
@ActiveProfiles("local")
class LocalTestAccountEnabledTest extends ApiTestSupport {

    private static final String ADMIN_EMAIL = "admin@cashnest.local";

    @Autowired
    private LocalTestAccountInitializer initializer;

    private int adminCount() {
        return jdbc.queryForObject("SELECT count(*) FROM users WHERE email = ?", Integer.class, ADMIN_EMAIL);
    }

    private String adminHash() {
        return jdbc.queryForObject("SELECT password_hash FROM users WHERE email = ?", String.class, ADMIN_EMAIL);
    }

    @Test
    void localStartupCreatesTheAccountOnceWithBcryptHash() {
        assertThat(adminCount()).isEqualTo(1);
        assertThat(adminHash()).isNotEqualTo("admin").hasSize(60);
        assertThat(new BCryptPasswordEncoder().matches("admin", adminHash())).isTrue();
    }

    @Test
    void runningAgainChangesNothingWhenTheAccountExists() throws Exception {
        String changedHash = new BCryptPasswordEncoder().encode("changed-password-1!");
        jdbc.update("UPDATE users SET password_hash = ? WHERE email = ?", changedHash, ADMIN_EMAIL);

        try {
            initializer.run(new DefaultApplicationArguments());

            assertThat(adminCount()).isEqualTo(1);
            assertThat(adminHash()).isEqualTo(changedHash);
        } finally {
            jdbc.update("UPDATE users SET password_hash = ? WHERE email = ?",
                    new BCryptPasswordEncoder().encode("admin"), ADMIN_EMAIL);
        }
    }

    @Test
    void testAccountCanLogInWithItsShortPassword() throws Exception {
        loginRequest(ADMIN_EMAIL, "admin").andExpect(status().isNoContent());
    }
}
