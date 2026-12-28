package com.cashnest.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cashnest.support.ApiTestSupport;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** 데이터 모델 §7 (1)~(3): V5가 만드는 ai_usages 테이블. */
class AiSchemaTest extends ApiTestSupport {

    private List<String> constraints(String type) {
        return jdbc.queryForList("""
                SELECT conname || ' ' || pg_get_constraintdef(oid)
                FROM pg_constraint
                WHERE conrelid = 'ai_usages'::regclass AND contype = ?
                """, String.class, type);
    }

    private long newUserId() throws Exception {
        return signupAndGetId(uniqueEmail());
    }

    private void insert(long userId, String feature, int usedCount) {
        jdbc.update("INSERT INTO ai_usages (user_id, feature, period_start, used_count, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, now(), now())", userId, feature, LocalDate.of(2026, 12, 27), usedCount);
    }

    @Test
    @DisplayName("(1) 컬럼이 데이터 모델 표와 같다")
    void columnsMatchDataModel() {
        List<Map<String, Object>> rows = jdbc.queryForList("""
                SELECT column_name, data_type, character_maximum_length, is_nullable, is_identity, identity_generation
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'ai_usages'
                """);
        List<String> columns = rows.stream().map(row -> row.get("column_name")
                + " " + row.get("data_type")
                + (row.get("character_maximum_length") == null ? "" : "(" + row.get("character_maximum_length") + ")")
                + ("NO".equals(row.get("is_nullable")) ? " NOT NULL" : " NULL")
                + ("YES".equals(row.get("is_identity")) ? " IDENTITY " + row.get("identity_generation") : "")).toList();

        assertThat(columns).containsExactlyInAnyOrder(
                "id bigint NOT NULL IDENTITY BY DEFAULT",
                "user_id bigint NOT NULL",
                "feature character varying(20) NOT NULL",
                "period_start date NOT NULL",
                "used_count integer NOT NULL",
                "created_at timestamp with time zone NOT NULL",
                "updated_at timestamp with time zone NOT NULL");
    }

    @Test
    @DisplayName("(1) 제약 이름과 정의가 데이터 모델 표와 같고 별도 인덱스가 없다")
    void constraintsMatchDataModel() {
        assertThat(constraints("p")).hasSize(1).allMatch(def -> def.endsWith(" PRIMARY KEY (id)"));
        assertThat(constraints("f"))
                .containsExactly("fk_ai_usages_user FOREIGN KEY (user_id) REFERENCES users(id)");
        assertThat(constraints("u")).containsExactly(
                "uk_ai_usages_user_id_feature_period_start UNIQUE (user_id, feature, period_start)");
        assertThat(constraints("c")).extracting(def -> def.substring(0, def.indexOf(' ')))
                .containsExactlyInAnyOrder("ck_ai_usages_feature", "ck_ai_usages_used_count");
        assertThat(constraints("c")).contains("ck_ai_usages_used_count CHECK ((used_count >= 0))");
        assertThat(jdbc.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = 'public' AND tablename = 'ai_usages'",
                String.class))
                .containsExactlyInAnyOrder("ai_usages_pkey", "uk_ai_usages_user_id_feature_period_start");
    }

    @Test
    @DisplayName("(1) feature CHECK의 값은 정확히 세 기능이다")
    void featureCheckListsExactlyTheThreeFeatures() {
        String definition = constraints("c").stream().filter(def -> def.startsWith("ck_ai_usages_feature "))
                .findFirst().orElseThrow(() -> new AssertionError("ck_ai_usages_feature가 없다"));
        List<String> codes = new ArrayList<>();
        Matcher matcher = Pattern.compile("'([A-Z_]+)'").matcher(definition);
        while (matcher.find()) {
            codes.add(matcher.group(1));
        }

        assertThat(codes).containsExactlyInAnyOrder("UPLOAD_SCAN", "REPORT", "CHAT");
    }

    @Test
    @DisplayName("(2) 같은 (user_id, feature, period_start)를 두 번 넣으면 유일 제약 위반이다")
    void duplicateRowViolatesTheUniqueConstraint() throws Exception {
        long userId = newUserId();
        insert(userId, "CHAT", 0);

        assertThatThrownBy(() -> insert(userId, "CHAT", 1))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_ai_usages_user_id_feature_period_start");
    }

    @Test
    @DisplayName("(3) 목록에 없는 feature는 CHECK 위반이다")
    void unknownFeatureViolatesTheCheck() throws Exception {
        long userId = newUserId();

        assertThatThrownBy(() -> insert(userId, "VOICE", 0))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_ai_usages_feature");
    }

    @Test
    @DisplayName("(3) 음수 used_count는 CHECK 위반이다")
    void negativeUsedCountViolatesTheCheck() throws Exception {
        long userId = newUserId();

        assertThatThrownBy(() -> insert(userId, "CHAT", -1))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ck_ai_usages_used_count");
    }
}
