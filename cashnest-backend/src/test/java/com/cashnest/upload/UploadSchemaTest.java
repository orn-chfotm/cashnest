package com.cashnest.upload;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.dao.DataIntegrityViolationException;

/** 데이터 모델 §8 필수 테스트 (1), (2): V6가 만드는 uploads 테이블. */
class UploadSchemaTest extends UploadTestSupport {

    private List<String> constraints(String type) {
        return jdbc.queryForList("""
                SELECT conname || ' ' || pg_get_constraintdef(oid)
                FROM pg_constraint
                WHERE conrelid = 'uploads'::regclass AND contype = ?
                """, String.class, type);
    }

    @Test
    @DisplayName("(1) 컬럼이 데이터 모델 표와 같다")
    void columnsMatchDataModel() {
        List<String> columns = jdbc.queryForList("""
                SELECT column_name || ' ' || data_type
                    || COALESCE('(' || character_maximum_length || ')', '')
                    || CASE is_nullable WHEN 'NO' THEN ' NOT NULL' ELSE ' NULL' END
                    || CASE is_identity WHEN 'YES' THEN ' IDENTITY' ELSE '' END
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'uploads'
                """, String.class);

        assertThat(columns).containsExactlyInAnyOrder(
                "id bigint NOT NULL IDENTITY",
                "user_id bigint NOT NULL",
                "status character varying(20) NOT NULL",
                "source_type character varying(20) NOT NULL",
                "file_name character varying(255) NOT NULL",
                "failure_code character varying(30) NULL",
                "duplicate_check character varying(20) NULL",
                "result text NULL",
                "candidate_count integer NULL",
                "error_count integer NULL",
                "duplicate_count integer NULL",
                "usage_period_start date NULL",
                "finished_at timestamp with time zone NULL",
                "expires_at timestamp with time zone NULL",
                "created_at timestamp with time zone NOT NULL",
                "updated_at timestamp with time zone NOT NULL");
    }

    @Test
    @DisplayName("(1) 제약과 인덱스의 이름이 데이터 모델과 같다")
    void constraintsAndIndexesMatchDataModel() {
        assertThat(constraints("f"))
                .containsExactly("fk_uploads_user FOREIGN KEY (user_id) REFERENCES users(id)");
        assertThat(constraints("c")).extracting(def -> def.substring(0, def.indexOf(' ')))
                .containsExactlyInAnyOrder("ck_uploads_status", "ck_uploads_source_type", "ck_uploads_failure_code",
                        "ck_uploads_duplicate_check", "ck_uploads_state");
        List<String> indexes = jdbc.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = 'public' AND tablename = 'uploads'",
                String.class);
        assertThat(indexes)
                .containsExactlyInAnyOrder("uploads_pkey", "uk_uploads_user_id_active", "idx_uploads_user_id");
        assertThat(jdbc.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE indexname = 'uk_uploads_user_id_active'", String.class))
                .singleElement().asString().startsWith("CREATE UNIQUE INDEX").contains("(user_id)", "WHERE",
                        "QUEUED", "PROCESSING");
    }

    private static Map<String, Object> base(String status) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("status", status);
        values.put("source_type", "TEXT");
        values.put("file_name", "a.txt");
        OffsetDateTime time = OffsetDateTime.parse("2026-12-29T03:00:00Z");
        if (status.equals("READY")) {
            values.put("result", "[]");
            values.put("candidate_count", 0);
            values.put("error_count", 0);
            values.put("duplicate_count", 0);
            values.put("duplicate_check", "DONE");
        }
        if (status.equals("FAILED")) {
            values.put("failure_code", "SERVER_STOPPED");
        }
        if (status.equals("READY") || status.equals("FAILED")) {
            values.put("finished_at", time);
            values.put("expires_at", time.plusDays(7));
        }
        values.put("created_at", time);
        values.put("updated_at", time);
        return values;
    }

    private void insert(long userId, Map<String, Object> values) {
        String columns = String.join(", ", values.keySet());
        String marks = values.keySet().stream().map(key -> "?").collect(Collectors.joining(", "));
        List<Object> arguments = new ArrayList<>();
        arguments.add(userId);
        arguments.addAll(values.values());
        jdbc.update("INSERT INTO uploads (user_id, " + columns + ") VALUES (?, " + marks + ")", arguments.toArray());
    }

    private static Stream<org.junit.jupiter.params.provider.Arguments> invalidStates() {
        List<org.junit.jupiter.params.provider.Arguments> cases = new ArrayList<>();
        for (String active : List.of("QUEUED", "PROCESSING")) {
            cases.add(change(active, "result", "[]"));
            cases.add(change(active, "candidate_count", 0));
            cases.add(change(active, "error_count", 0));
            cases.add(change(active, "duplicate_count", 0));
            cases.add(change(active, "duplicate_check", "DONE"));
            cases.add(change(active, "failure_code", "AI_UNAVAILABLE"));
            cases.add(change(active, "finished_at", OffsetDateTime.parse("2026-12-29T03:00:00Z")));
            cases.add(change(active, "expires_at", OffsetDateTime.parse("2026-12-29T03:00:00Z")));
        }
        for (String column : List.of("result", "candidate_count", "error_count", "duplicate_count",
                "duplicate_check", "finished_at", "expires_at")) {
            cases.add(change("READY", column, null));
        }
        cases.add(change("READY", "failure_code", "AI_UNAVAILABLE"));
        cases.add(change("READY", "usage_period_start", LocalDate.of(2026, 12, 29)));
        for (String column : List.of("failure_code", "finished_at", "expires_at")) {
            cases.add(change("FAILED", column, null));
        }
        cases.add(change("FAILED", "result", "[]"));
        cases.add(change("FAILED", "candidate_count", 0));
        cases.add(change("FAILED", "error_count", 0));
        cases.add(change("FAILED", "duplicate_count", 0));
        cases.add(change("FAILED", "duplicate_check", "DONE"));
        cases.add(change("FAILED", "usage_period_start", LocalDate.of(2026, 12, 29)));
        return cases.stream();
    }

    private static org.junit.jupiter.params.provider.Arguments change(String status, String column, Object value) {
        return org.junit.jupiter.params.provider.Arguments.of(status, column, value);
    }

    @ParameterizedTest(name = "{0} {1}={2}")
    @MethodSource("invalidStates")
    @DisplayName("(1) ck_uploads_state를 어기는 조합은 거절된다")
    void invalidStateCombinationsAreRejected(String status, String column, Object value) throws Exception {
        long userId = newUserId();
        Map<String, Object> values = base(status);
        values.put(column, value);

        assertThatThrownBy(() -> insert(userId, values))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_uploads_state");
    }

    @Test
    @DisplayName("(1) 상태별 올바른 조합은 들어간다. 진행 중은 예약 날짜가 있어도 되고 없어도 된다")
    void validStateCombinationsAreAccepted() throws Exception {
        for (String status : List.of("QUEUED", "PROCESSING", "READY", "FAILED")) {
            insert(newUserId(), base(status));
        }
        Map<String, Object> reserved = base("QUEUED");
        reserved.put("usage_period_start", LocalDate.of(2026, 12, 29));
        insert(newUserId(), reserved);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM uploads", Integer.class)).isEqualTo(5);
    }

    @Test
    @DisplayName("(1) 목록에 없는 enum 값은 CHECK 위반이다")
    void unknownEnumValuesAreRejected() throws Exception {
        long userId = newUserId();
        Map<String, Object> source = base("QUEUED");
        source.put("source_type", "VOICE");

        assertThatThrownBy(() -> insert(userId, source))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_uploads_source_type");
        Map<String, Object> failure = base("FAILED");
        failure.put("failure_code", "OTHER");
        assertThatThrownBy(() -> insert(userId, failure))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_uploads_failure_code");
    }

    @Test
    @DisplayName("(2) 진행 중이 있으면 QUEUED는 유일 위반이고 READY·FAILED만 있으면 들어간다")
    void onlyOneActiveUploadPerUser() throws Exception {
        long busy = newUserId();
        insert(busy, base("PROCESSING"));

        assertThatThrownBy(() -> insert(busy, base("QUEUED")))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_uploads_user_id_active");

        long idle = newUserId();
        insert(idle, base("READY"));
        insert(idle, base("FAILED"));
        insert(idle, base("QUEUED"));
        assertThat(uploadCount(idle)).isEqualTo(3);
    }
}
