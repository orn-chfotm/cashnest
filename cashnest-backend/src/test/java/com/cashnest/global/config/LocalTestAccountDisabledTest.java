package com.cashnest.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

/** Architecture section 8, required test 1: without the local profile there is no Bean and no account. */
class LocalTestAccountDisabledTest extends ApiTestSupport {

    @Autowired
    private ApplicationContext applicationContext;

    @Test
    void withoutLocalProfileNoInitializerBeanAndNoAccount() {
        assertThat(applicationContext.getBeanNamesForType(LocalTestAccountInitializer.class)).isEmpty();
        assertThat(jdbc.queryForObject(
                "SELECT count(*) FROM users WHERE email = 'admin@cashnest.local'", Integer.class)).isZero();
    }
}
