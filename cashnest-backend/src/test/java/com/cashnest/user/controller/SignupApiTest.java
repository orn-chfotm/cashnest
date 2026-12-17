package com.cashnest.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import com.cashnest.support.SetCookie;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MvcResult;

/** S1, S2, S3, S4, S5, S6 (S7 is in UserRegisteredEventTest) */
class SignupApiTest extends ApiTestSupport {

    private static String invalid(String field, String reason) {
        return "{\"code\":\"INVALID_INPUT\",\"message\":\"입력값을 확인해주세요.\",\"details\":[{\"field\":\""
                + field + "\",\"reason\":\"" + reason + "\"}]}";
    }

    private int userCount(String email) {
        return jdbc.queryForObject("SELECT count(*) FROM users WHERE email = ?", Integer.class, email);
    }

    @Test
    void signupReturnsCreatedWithIdAndEmailAndNoTokenCookie() throws Exception {
        String email = uniqueEmail();

        MvcResult result = signup(email, VALID_PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.*", hasSize(1)))
                .andExpect(jsonPath("$.data.*", hasSize(2)))
                .andExpect(jsonPath("$.data.email").value(email))
                .andExpect(jsonPath("$.data.id").isNumber())
                .andReturn();

        assertThat(SetCookie.find(result.getResponse(), "access_token")).isEmpty();
        assertThat(SetCookie.find(result.getResponse(), "refresh_token")).isEmpty();
        assertThat(userCount(email)).isEqualTo(1);
    }

    @Test
    void signupTrimsAndLowercasesEmail() throws Exception {
        String normalized = uniqueEmail();
        String raw = "  " + normalized.replace("user-", "User-").replace("@example.com", "@Example.COM") + " ";

        signup(raw, VALID_PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value(normalized));

        assertThat(userCount(normalized)).isEqualTo(1);
    }

    @Test
    void signupStoresBCryptHashOnly() throws Exception {
        String email = uniqueEmail();
        signupAndGetId(email);

        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE email = ?", String.class, email);

        assertThat(hash).isNotEqualTo(VALID_PASSWORD).hasSize(60).startsWith("$2");
        assertThat(new BCryptPasswordEncoder().matches(VALID_PASSWORD, hash)).isTrue();
    }

    @Test
    void blankEmailReturnsBadRequestWithDetail() throws Exception {
        signup("", VALID_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalid("email", "이메일을 입력해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void missingEmailReturnsBadRequestWithDetail() throws Exception {
        signup(null, VALID_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalid("email", "이메일을 입력해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void malformedEmailReturnsBadRequestWithDetail() throws Exception {
        signup("not-an-email", VALID_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalid("email", "이메일 형식이 올바르지 않습니다."), JsonCompareMode.STRICT));
    }

    @Test
    void tooLongEmailReturnsBadRequestWithDetail() throws Exception {
        String email255 = "a".repeat(64) + "@" + "b".repeat(63) + "." + "c".repeat(63) + "." + "d".repeat(62);
        assertThat(email255).hasSize(255);

        signup(email255, VALID_PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(content().json(invalid("email", "이메일은 254자 이하로 입력해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void shortPasswordReturnsOnlyLengthDetail() throws Exception {
        signup(uniqueEmail(), "Abcd1234!@#")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(
                        invalid("password", "비밀번호는 12자 이상 16자 이하로 입력해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void longPasswordReturnsOnlyLengthDetail() throws Exception {
        signup(uniqueEmail(), "Abcd1234!@#$wxyzv")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(
                        invalid("password", "비밀번호는 12자 이상 16자 이하로 입력해주세요."), JsonCompareMode.STRICT));
    }

    @Test
    void koreanPasswordOfValidLengthReturnsOnlyPatternDetail() throws Exception {
        signup(uniqueEmail(), "가나다라마바사아자차카타")
                .andExpect(status().isBadRequest())
                .andExpect(content().json(
                        invalid("password", "비밀번호는 영문, 숫자, 특수문자를 각각 1개 이상 포함하고 공백·한글 없이 입력해주세요."),
                        JsonCompareMode.STRICT));
    }

    @Test
    void multipleViolationsReturnOneDetailPerViolatedConstraint() throws Exception {
        signup("bad", "short")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_INPUT"))
                .andExpect(jsonPath("$.details", hasSize(3)))
                .andExpect(jsonPath("$.details[*].reason", containsInAnyOrder(
                        "이메일 형식이 올바르지 않습니다.",
                        "비밀번호는 12자 이상 16자 이하로 입력해주세요.",
                        "비밀번호는 영문, 숫자, 특수문자를 각각 1개 이상 포함하고 공백·한글 없이 입력해주세요.")));
    }

    @Test
    void invalidRequestDoesNotCreateUser() throws Exception {
        String email = uniqueEmail();

        signup(email, "short").andExpect(status().isBadRequest());

        assertThat(userCount(email)).isZero();
    }

    @Test
    void duplicateEmailReturnsConflict() throws Exception {
        String email = uniqueEmail();
        signupAndGetId(email);

        signup(email, VALID_PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(content().json(EMAIL_DUPLICATED_BODY, JsonCompareMode.STRICT));

        assertThat(userCount(email)).isEqualTo(1);
    }

    @Test
    void emailDifferingOnlyByCaseAndSpacesReturnsConflict() throws Exception {
        String email = uniqueEmail();
        signupAndGetId(email);

        signup("  " + email.toUpperCase() + "  ", VALID_PASSWORD)
                .andExpect(status().isConflict())
                .andExpect(content().json(EMAIL_DUPLICATED_BODY, JsonCompareMode.STRICT));

        assertThat(userCount(email)).isEqualTo(1);
    }

    @Test
    void concurrentSignupsWithSameEmailCreateOneUserAndRestAreConflict() throws Exception {
        String email = uniqueEmail();
        int threads = 8;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        List<Future<Integer>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    go.await();
                    return signup(email, VALID_PASSWORD).andReturn().getResponse().getStatus();
                }));
            }
            ready.await();
            go.countDown();
            List<Integer> statuses = new ArrayList<>();
            for (Future<Integer> future : futures) {
                statuses.add(future.get());
            }

            assertThat(statuses).containsOnly(201, 409);
            assertThat(statuses.stream().filter(s -> s == 201).count()).isEqualTo(1);
            assertThat(userCount(email)).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }
}
