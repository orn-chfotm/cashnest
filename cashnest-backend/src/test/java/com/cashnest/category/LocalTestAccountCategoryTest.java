package com.cashnest.category;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

/** E4: 시작할 때 만든 local 테스트 계정은 복사된 카테고리 17개를 가진다(아키텍처 8절). */
@ActiveProfiles("local")
class LocalTestAccountCategoryTest extends CategoryApiTestSupport {

    @Test
    void testAccountHasTheDefaultCategories() {
        assertThat(rowsOf(userIdOf("admin@cashnest.local"))).containsExactlyElementsOf(DEFAULT_ROWS);
    }
}
