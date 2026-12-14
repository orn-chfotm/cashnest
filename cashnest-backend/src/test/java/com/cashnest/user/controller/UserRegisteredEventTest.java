package com.cashnest.user.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.support.ApiTestSupport;
import com.cashnest.user.domain.UserRegisteredEvent;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.event.EventListener;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** S7: the registration service publishes UserRegisteredEvent(userId) inside the same transaction. */
@RecordApplicationEvents
@Import(UserRegisteredEventTest.ListenerConfig.class)
class UserRegisteredEventTest extends ApiTestSupport {

    @Autowired
    private ApplicationEvents events;

    @Autowired
    private ProbeListener probe;

    @AfterEach
    void resetProbe() {
        probe.failOnEvent.set(false);
        probe.transactionActive.clear();
    }

    @Test
    void signupPublishesEventWithNewUserId() throws Exception {
        long userId = signupAndGetId(uniqueEmail());

        List<UserRegisteredEvent> published = events.stream(UserRegisteredEvent.class).toList();
        assertThat(published).containsExactly(new UserRegisteredEvent(userId));
    }

    @Test
    void eventIsPublishedInsideATransaction() throws Exception {
        signupAndGetId(uniqueEmail());

        assertThat(probe.transactionActive).containsExactly(true);
    }

    @Test
    void failingListenerRollsBackTheSignup() throws Exception {
        String email = uniqueEmail();
        probe.failOnEvent.set(true);

        signup(email, VALID_PASSWORD).andExpect(status().isInternalServerError());

        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE email = ?", Integer.class, email)).isZero();
    }

    @Test
    void failedSignupPublishesNoEvent() throws Exception {
        signup(uniqueEmail(), "short").andExpect(status().isBadRequest());

        assertThat(events.stream(UserRegisteredEvent.class).count()).isZero();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ListenerConfig {

        @Bean
        ProbeListener probeListener() {
            return new ProbeListener();
        }
    }

    static class ProbeListener {

        final AtomicBoolean failOnEvent = new AtomicBoolean(false);
        final List<Boolean> transactionActive = new CopyOnWriteArrayList<>();

        @EventListener
        void on(UserRegisteredEvent event) {
            transactionActive.add(TransactionSynchronizationManager.isActualTransactionActive());
            if (failOnEvent.get()) {
                throw new IllegalStateException("listener failure for rollback test");
            }
        }
    }
}
