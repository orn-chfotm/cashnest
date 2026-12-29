package com.cashnest.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.support.ApiTestSupport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

/** D1: V1과 V2는 데이터 모델 2, 3절과 일치하고, 앱은 ddl-auto validate로 시작된다. */
class FlywayMigrationTest extends ApiTestSupport {

    @Value("${spring.jpa.hibernate.ddl-auto}")
    private String ddlAuto;

    private List<String> columns(String table) {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT column_name, data_type, character_maximum_length, is_nullable, is_identity, identity_generation
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = ?
                """, table);
        return rows.stream().map(row -> row.get("column_name")
                + " " + row.get("data_type")
                + (row.get("character_maximum_length") == null ? "" : "(" + row.get("character_maximum_length") + ")")
                + ("NO".equals(row.get("is_nullable")) ? " NOT NULL" : " NULL")
                + ("YES".equals(row.get("is_identity")) ? " IDENTITY " + row.get("identity_generation") : "")).toList();
    }

    private List<String> constraints(String table, String type) {
        return jdbc.queryForList("""
                SELECT conname || ' ' || pg_get_constraintdef(oid)
                FROM pg_constraint
                WHERE conrelid = ?::regclass AND contype = ?
                """, String.class, table, type);
    }

    @Test
    void migrationsAreAppliedInOrderWithExpectedDescriptions() {
        List<String> history = jdbc.queryForList(
                "SELECT version || ' ' || description || ' ' || success FROM flyway_schema_history ORDER BY installed_rank",
                String.class);

        assertThat(history).containsExactly(
                "1 create users true", "2 create refresh tokens true", "3 create categories true",
                "4 create ledgers true", "5 create ai usages true", "6 create uploads true");
    }

    @Test
    void ddlAutoIsValidate() {
        assertThat(ddlAuto).isEqualTo("validate");
        assertThat(columns("users")).isNotEmpty();
    }

    @Test
    void usersTableMatchesDataModel() {
        assertThat(columns("users")).containsExactlyInAnyOrder(
                "id bigint NOT NULL IDENTITY BY DEFAULT",
                "email character varying(254) NOT NULL",
                "password_hash character varying(100) NOT NULL",
                "created_at timestamp with time zone NOT NULL",
                "updated_at timestamp with time zone NOT NULL");
        assertThat(constraints("users", "u")).containsExactly("uk_users_email UNIQUE (email)");
        assertThat(constraints("users", "p")).hasSize(1).allMatch(def -> def.endsWith(" PRIMARY KEY (id)"));
        assertThat(constraints("users", "f")).isEmpty();
        assertThat(constraints("users", "c")).isEmpty();
    }

    @Test
    void refreshTokensTableMatchesDataModel() {
        assertThat(columns("refresh_tokens")).containsExactlyInAnyOrder(
                "id bigint NOT NULL IDENTITY BY DEFAULT",
                "user_id bigint NOT NULL",
                "token_hash character varying(64) NOT NULL",
                "expires_at timestamp with time zone NOT NULL",
                "created_at timestamp with time zone NOT NULL",
                "updated_at timestamp with time zone NOT NULL");
        assertThat(constraints("refresh_tokens", "u"))
                .containsExactly("uk_refresh_tokens_token_hash UNIQUE (token_hash)");
        assertThat(constraints("refresh_tokens", "f"))
                .containsExactly("fk_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users(id)");
        assertThat(constraints("refresh_tokens", "p")).hasSize(1).allMatch(def -> def.endsWith(" PRIMARY KEY (id)"));
        assertThat(constraints("refresh_tokens", "c")).isEmpty();
    }

    @Test
    void refreshTokensUserIdIndexExists() {
        List<String> indexes = jdbc.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND indexname = 'idx_refresh_tokens_user_id'",
                String.class);

        assertThat(indexes).containsExactly(
                "CREATE INDEX idx_refresh_tokens_user_id ON public.refresh_tokens USING btree (user_id)");
    }
}
