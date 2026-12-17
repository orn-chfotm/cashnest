package com.cashnest.category;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * D3, data model section 4 default-category required test 3. The probe runs in its own schema (d3_probe) of the
 * test database, so the tables of the application context (schema public) are not touched or mixed.
 */
class ExistingMemberMigrationTest extends CategoryApiTestSupport {

    private static final String SCHEMA = "d3_probe";

    @Autowired
    private DataSource dataSource;

    private Flyway flywayUpTo(String targetVersion) {
        return Flyway.configure()
                .dataSource(dataSource)
                .schemas(SCHEMA)
                .createSchemas(true)
                .locations("classpath:db/migration")
                .target(targetVersion)
                .load();
    }

    @AfterEach
    void dropProbeSchema() {
        jdbc.execute("DROP SCHEMA IF EXISTS " + SCHEMA + " CASCADE");
    }

    private long insertUser(String email) {
        return jdbc.queryForObject("INSERT INTO " + SCHEMA + ".users (email, password_hash, created_at, updated_at) "
                + "VALUES (?, ?, now(), now()) RETURNING id", Long.class, email, "x".repeat(60));
    }

    private List<String> rowsOfProbe(long userId) {
        return jdbc.queryForList("SELECT type || '|' || name || '|' || color || '|' || icon || '|' || sort_order "
                + "FROM " + SCHEMA + ".categories WHERE user_id = ? ORDER BY type, sort_order, id", String.class, userId);
    }

    @Test
    void migratingToV3CopiesTheDefaultsToMembersThatAlreadyExist() {
        flywayUpTo("2").migrate();
        assertThat(jdbc.queryForObject("SELECT to_regclass('" + SCHEMA + ".categories')::text", String.class)).isNull();
        long first = insertUser("before-v3-1@example.com");
        long second = insertUser("before-v3-2@example.com");

        flywayUpTo("3").migrate();

        assertThat(rowsOfProbe(first)).containsExactlyElementsOf(DEFAULT_ROWS);
        assertThat(rowsOfProbe(second)).containsExactlyElementsOf(DEFAULT_ROWS);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM " + SCHEMA + ".categories", Integer.class)).isEqualTo(34);
    }
}
