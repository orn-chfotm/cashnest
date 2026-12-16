package com.cashnest.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.user.service.UserService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** Data model section 4 default-category required tests 2, 4, 9 (E1, E2, E4). */
class DefaultCategoryCopyTest extends CategoryApiTestSupport {

    @Autowired
    private UserService userService;

    private int totalRows() {
        return jdbc.queryForObject("SELECT count(*) FROM categories", Integer.class);
    }

    /** E1, required tests 2 and 9: type, name, color, icon and sort_order of the template. */
    @Test
    void signupCopiesTheSeventeenTemplateRows() throws Exception {
        long userId = signupAndGetId(uniqueEmail());

        assertThat(rowsOf(userId)).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /** E1: other members' rows and the template do not change. */
    @Test
    void signupLeavesOtherMembersAndTheTemplateUnchanged() throws Exception {
        long otherId = signupAndGetId(uniqueEmail());
        keepOnly(otherId, "EXPENSE", 3); // the other member changed its own categories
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

    /** E1: each signup gets its own copy. */
    @Test
    void twoSignupsEachGetSeventeenRows() throws Exception {
        long first = signupAndGetId(uniqueEmail());
        long second = signupAndGetId(uniqueEmail());

        assertThat(countOf(first)).isEqualTo(17);
        assertThat(countOf(second)).isEqualTo(17);
    }

    /** E4: the local test account goes through the same registration method (UserService.register). */
    @Test
    void registerMethodUsedByTheTestAccountCopiesTheRows() {
        long userId = userService.register(uniqueEmail(), VALID_PASSWORD).id();

        assertThat(rowsOf(userId)).containsExactlyElementsOf(DEFAULT_ROWS);
    }

    /**
     * E2, required test 4. The copy is broken at the database (a CHECK that rejects every new categories row),
     * so the test does not depend on how the listener copies (JDBC or JPA) and runs the real listener.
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
