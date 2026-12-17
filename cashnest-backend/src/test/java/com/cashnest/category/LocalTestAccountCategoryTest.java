package com.cashnest.category;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

/** E4: the local test account created at startup has the 17 copied categories (architecture section 8). */
@ActiveProfiles("local")
class LocalTestAccountCategoryTest extends CategoryApiTestSupport {

    @Test
    void testAccountHasTheDefaultCategories() {
        assertThat(rowsOf(userIdOf("admin@cashnest.local"))).containsExactlyElementsOf(DEFAULT_ROWS);
    }
}
