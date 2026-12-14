package com.cashnest.user.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.support.ApiTestSupport;
import com.querydsl.core.types.EntityPath;
import com.querydsl.jpa.impl.JPAQueryFactory;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * D2: the first entities generate Q classes and a QueryDSL query runs. Q classes are looked up by name so this
 * test compiles before the entities exist (assumed names: user.domain.User, user.domain.RefreshToken).
 */
class QueryDslGenerationTest extends ApiTestSupport {

    @Autowired
    private JPAQueryFactory queryFactory;

    @SuppressWarnings("unchecked")
    private List<Object> selectAll(String qClassName, String staticField) throws Exception {
        EntityPath<Object> path = (EntityPath<Object>) Class.forName(qClassName).getField(staticField).get(null);
        return queryFactory.selectFrom(path).fetch();
    }

    @Test
    void qUserIsGeneratedAndQueryReturnsSignedUpUsers() throws Exception {
        long userId = signupAndGetId(uniqueEmail());

        List<Object> users = selectAll("com.cashnest.user.domain.QUser", "user");

        assertThat(users).hasSize(jdbc.queryForObject("SELECT count(*) FROM users", Integer.class));
        assertThat(userId).isPositive();
    }

    @Test
    void qRefreshTokenIsGeneratedAndQueryReturnsIssuedTokens() throws Exception {
        signupAndLogin(uniqueEmail());

        List<Object> tokens = selectAll("com.cashnest.user.domain.QRefreshToken", "refreshToken");

        assertThat(tokens).hasSize(jdbc.queryForObject("SELECT count(*) FROM refresh_tokens", Integer.class));
        assertThat(tokens).isNotEmpty();
    }
}
