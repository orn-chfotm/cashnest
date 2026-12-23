package com.cashnest.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.user.service.UserService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** 데이터 모델 4절 기본 카테고리 필수 테스트 2, 4, 9(E1, E2, E4). */
class DefaultCategoryCopyTest extends CategoryApiTestSupport {

    @Autowired
    private UserService userService;

    private int totalRows() {
        return jdbc.queryForObject("SELECT count(*) FROM categories", Integer.class);
    }

    /** E1, 필수 테스트 2, 9: 템플릿의 type, name, color, icon, sort_order. */
    @Test
    void signupCopiesTheSeventeenTemplateRows() throws Exception {
        long userId = signupAndGetId(uniqueEmail());

        assertThat(rowsOf(userId)).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /** E1: 다른 사용자의 행과 템플릿은 바뀌지 않는다. */
    @Test
    void signupLeavesOtherMembersAndTheTemplateUnchanged() throws Exception {
        long otherId = signupAndGetId(uniqueEmail());
        keepOnly(otherId, "EXPENSE", 3); // 다른 사용자가 자기 카테고리를 바꿨다
        List<String> otherBefore = rowsOf(otherId);
        List<String> templateBefore = jdbc.queryForList(
                "SELECT type || '|' || name || '|' || color || '|' || icon || '|' || sort_order "
                        + "FROM default_categories ORDER BY type, sort_order", String.class);
        int totalBefore = totalRows();

        signupAndGetId(uniqueEmail());

        assertThat(rowsOf(otherId)).containsExactlyElementsOf(otherBefore);
        assertThat(totalRows()).isEqualTo(totalBefore + 17);
        assertThat(jdbc.queryForList("SELECT type || '|' || name || '|' || color || '|' || icon || '|' || sort_order "
                + "FROM default_categories ORDER BY type, sort_order", String.class))
                .containsExactlyElementsOf(templateBefore);
    }

    /** E1: 가입마다 각자의 복사본을 받는다. */
    @Test
    void twoSignupsEachGetSeventeenRows() throws Exception {
        long first = signupAndGetId(uniqueEmail());
        long second = signupAndGetId(uniqueEmail());

        assertThat(countOf(first)).isEqualTo(17);
        assertThat(countOf(second)).isEqualTo(17);
    }

    /** E4: local 테스트 계정도 같은 가입 메서드(UserService.register)를 거친다. */
    @Test
    void registerMethodUsedByTheTestAccountCopiesTheRows() {
        long userId = userService.register(uniqueEmail(), VALID_PASSWORD).id();

        assertThat(rowsOf(userId)).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /**
     * E2, 필수 테스트 4. 복사를 데이터베이스에서 깨뜨리므로(새 categories 행을 모두 거부하는 CHECK),
     * 이 테스트는 listener가 복사하는 방식(JDBC 또는 JPA)에 의존하지 않고 실제 listener를 실행한다.
     */
    @Test
    void failingCopyRollsBackTheSignup() throws Exception {
        String email = uniqueEmail();
        jdbc.execute("ALTER TABLE categories ADD CONSTRAINT ck_probe_reject_all CHECK (false) NOT VALID");
        int totalBefore;
        try {
            totalBefore = totalRows();

            signup(email, VALID_PASSWORD).andExpect(status().isInternalServerError());
        } finally {
            jdbc.execute("ALTER TABLE categories DROP CONSTRAINT IF EXISTS ck_probe_reject_all");
        }

        assertThat(jdbc.queryForObject("SELECT count(*) FROM users WHERE email = ?", Integer.class, email)).isZero();
        assertThat(totalRows()).isEqualTo(totalBefore);
    }
}
