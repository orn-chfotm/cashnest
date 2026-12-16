package com.cashnest.category;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** D1, D2, D4 (data model section 4 default-category required test 1). */
class CategorySchemaTest extends CategoryApiTestSupport {

    static final List<String> COLORS = List.of("RED", "ORANGE", "YELLOW", "LIME", "GREEN", "TEAL", "SKY", "BLUE",
            "INDIGO", "PURPLE", "PINK", "GRAY");
    static final List<String> ICONS = List.of("UTENSILS", "COFFEE", "BUS", "HOUSE", "SHOPPING_BASKET", "HEART_PULSE",
            "CLAPPERBOARD", "SHOPPING_BAG", "BOOK_OPEN", "GIFT", "PIGGY_BANK", "ELLIPSIS", "WALLET", "BRIEFCASE",
            "HAND_COINS", "LANDMARK", "CAR", "FUEL", "TRAIN", "PLANE", "SMARTPHONE", "WIFI", "SHIRT", "SCISSORS",
            "GAMEPAD", "MUSIC", "DUMBBELL", "PILL", "BABY", "DOG", "BEER", "PIZZA", "RECEIPT", "CREDIT_CARD", "COINS",
            "TAG");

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

    /** The quoted codes in a CHECK definition, e.g. 'RED'::character varying gives RED. */
    private List<String> codesIn(String checkDefinition) {
        List<String> codes = new ArrayList<>();
        Matcher matcher = Pattern.compile("'([A-Z_]+)'").matcher(checkDefinition);
        while (matcher.find()) {
            codes.add(matcher.group(1));
        }
        return codes;
    }

    private String checkOf(String table, String name) {
        return constraints(table, "c").stream().filter(def -> def.startsWith(name + " ")).findFirst()
                .orElseThrow(() -> new AssertionError("no CHECK named " + name + " on " + table));
    }

    @Test
    void categoriesTableMatchesDataModel() {
        assertThat(columns("categories")).containsExactlyInAnyOrder(
                "id bigint NOT NULL IDENTITY BY DEFAULT",
                "user_id bigint NOT NULL",
                "type character varying(20) NOT NULL",
                "name character varying(20) NOT NULL",
                "color character varying(20) NOT NULL",
                "icon character varying(30) NOT NULL",
                "sort_order integer NOT NULL",
                "created_at timestamp with time zone NOT NULL",
                "updated_at timestamp with time zone NOT NULL");
    }

    @Test
    void categoriesConstraintsAndIndexMatchDataModel() {
        assertThat(constraints("categories", "p")).hasSize(1).allMatch(def -> def.endsWith(" PRIMARY KEY (id)"));
        assertThat(constraints("categories", "f"))
                .containsExactly("fk_categories_user FOREIGN KEY (user_id) REFERENCES users(id)");
        // only the (id, user_id) unique: no unique on the name
        assertThat(constraints("categories", "u")).containsExactly("uk_categories_id_user_id UNIQUE (id, user_id)");
        assertThat(constraints("categories", "c").stream().map(def -> def.substring(0, def.indexOf(' '))).toList())
                .containsExactlyInAnyOrder("ck_categories_type", "ck_categories_color", "ck_categories_icon");
        assertThat(jdbc.queryForList("SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' "
                + "AND indexname = 'idx_categories_user_id_type_sort_order'", String.class)).containsExactly(
                "CREATE INDEX idx_categories_user_id_type_sort_order ON public.categories "
                        + "USING btree (user_id, type, sort_order)");
    }

    @Test
    void defaultCategoriesTableMatchesDataModel() {
        assertThat(columns("default_categories")).containsExactlyInAnyOrder(
                "id bigint NOT NULL IDENTITY BY DEFAULT",
                "type character varying(20) NOT NULL",
                "name character varying(20) NOT NULL",
                "color character varying(20) NOT NULL",
                "icon character varying(30) NOT NULL",
                "sort_order integer NOT NULL",
                "created_at timestamp with time zone NOT NULL",
                "updated_at timestamp with time zone NOT NULL");
        assertThat(constraints("default_categories", "p")).hasSize(1)
                .allMatch(def -> def.endsWith(" PRIMARY KEY (id)"));
        assertThat(constraints("default_categories", "f")).isEmpty();
        assertThat(constraints("default_categories", "u"))
                .containsExactly("uk_default_categories_type_sort_order UNIQUE (type, sort_order)");
        assertThat(constraints("default_categories", "c").stream()
                .map(def -> def.substring(0, def.indexOf(' '))).toList())
                .containsExactlyInAnyOrder("ck_default_categories_type", "ck_default_categories_color",
                        "ck_default_categories_icon");
    }

    @Test
    void checkConstraintsListExactlyTheFixedCodes() {
        assertThat(codesIn(checkOf("categories", "ck_categories_type"))).containsExactlyInAnyOrder("INCOME", "EXPENSE");
        assertThat(codesIn(checkOf("categories", "ck_categories_color"))).containsExactlyInAnyOrderElementsOf(COLORS);
        assertThat(codesIn(checkOf("categories", "ck_categories_icon"))).containsExactlyInAnyOrderElementsOf(ICONS);
        assertThat(codesIn(checkOf("default_categories", "ck_default_categories_type")))
                .containsExactlyInAnyOrder("INCOME", "EXPENSE");
        assertThat(codesIn(checkOf("default_categories", "ck_default_categories_color")))
                .containsExactlyInAnyOrderElementsOf(COLORS);
        assertThat(codesIn(checkOf("default_categories", "ck_default_categories_icon")))
                .containsExactlyInAnyOrderElementsOf(ICONS);
    }

    /** D2, required test 1: letter-by-letter literals, middle dot included. */
    @Test
    void defaultCategoriesHoldTheListInSortOrder() {
        List<String> rows = jdbc.queryForList("""
                SELECT type || '|' || name || '|' || color || '|' || icon || '|' || sort_order
                FROM default_categories ORDER BY type, sort_order
                """, String.class);

        assertThat(rows).containsExactly(
                "EXPENSE|식비|ORANGE|UTENSILS|1",
                "EXPENSE|카페·간식|YELLOW|COFFEE|2",
                "EXPENSE|교통|BLUE|BUS|3",
                "EXPENSE|주거·통신|TEAL|HOUSE|4",
                "EXPENSE|생활용품|LIME|SHOPPING_BASKET|5",
                "EXPENSE|의료·건강|RED|HEART_PULSE|6",
                "EXPENSE|문화·여가|PURPLE|CLAPPERBOARD|7",
                "EXPENSE|쇼핑|PINK|SHOPPING_BAG|8",
                "EXPENSE|교육|INDIGO|BOOK_OPEN|9",
                "EXPENSE|경조사|SKY|GIFT|10",
                "EXPENSE|저축|GREEN|PIGGY_BANK|11",
                "EXPENSE|기타|GRAY|ELLIPSIS|12",
                "INCOME|월급|BLUE|WALLET|1",
                "INCOME|부수입|TEAL|BRIEFCASE|2",
                "INCOME|용돈|PINK|HAND_COINS|3",
                "INCOME|금융수입|GREEN|LANDMARK|4",
                "INCOME|기타|GRAY|ELLIPSIS|5");
    }

    private void assertCategoryInsertRejected(long userId, String type, String color, String icon, String constraint) {
        assertThatThrownBy(() -> insertRow(userId, type, "검사", color, icon, 1))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining(constraint);
    }

    /** D4: the CHECK constraints of categories reject codes outside the fixed lists. */
    @Test
    void categoriesCheckRejectsValuesOutsideTheLists() throws Exception {
        long userId = signupAndGetId(uniqueEmail());
        insertRow(userId, "EXPENSE", "정상", "RED", "TAG", 99); // a valid row passes, so the failures below are the CHECKs

        assertCategoryInsertRejected(userId, "SAVING", "RED", "TAG", "ck_categories_type");
        assertCategoryInsertRejected(userId, "EXPENSE", "MAGENTA", "TAG", "ck_categories_color");
        assertCategoryInsertRejected(userId, "EXPENSE", "RED", "ROCKET", "ck_categories_icon");
    }

    /** D4: the CHECK constraints of default_categories reject codes outside the fixed lists. */
    @Test
    void defaultCategoriesCheckRejectsValuesOutsideTheLists() {
        String sql = "INSERT INTO default_categories (type, name, color, icon, sort_order, created_at, updated_at) "
                + "VALUES (?, '검사', ?, ?, 999, now(), now())";
        try {
            assertThatThrownBy(() -> jdbc.update(sql, "SAVING", "RED", "TAG"))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_default_categories_type");
            assertThatThrownBy(() -> jdbc.update(sql, "EXPENSE", "MAGENTA", "TAG"))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_default_categories_color");
            assertThatThrownBy(() -> jdbc.update(sql, "EXPENSE", "RED", "ROCKET"))
                    .isInstanceOf(DataIntegrityViolationException.class)
                    .hasMessageContaining("ck_default_categories_icon");
        } finally {
            jdbc.update("DELETE FROM default_categories WHERE sort_order = 999");
        }
    }

    /** D1: no unique on the name, and the same name, color and icon can be stored twice. */
    @Test
    void sameNameColorAndIconCanBeStoredTwice() throws Exception {
        long userId = signupAndGetId(uniqueEmail());

        insertRow(userId, "EXPENSE", "같은이름", "RED", "TAG", 98);
        insertRow(userId, "EXPENSE", "같은이름", "RED", "TAG", 98);

        assertThat(jdbc.queryForObject("SELECT count(*) FROM categories WHERE user_id = ? AND name = '같은이름'",
                Integer.class, userId)).isEqualTo(2);
    }
}
