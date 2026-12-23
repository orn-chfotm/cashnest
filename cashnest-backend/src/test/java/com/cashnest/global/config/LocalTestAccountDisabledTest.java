package com.cashnest.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.support.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

/** 아키텍처 8절, 필수 테스트 1: local 프로필이 없으면 Bean도 계정도 없다. */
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
