package com.cashnest.ledger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/** M1 to M5 (data model sections 5 and 6): V4 creates ledgers, tags and ledger_tags exactly as documented. */
class LedgerSchemaTest extends LedgerApiTestSupport {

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

    private List<String> constraintNames(String table, String type) {
        return constraints(table, type).stream().map(def -> def.substring(0, def.indexOf(' '))).toList();
    }

    private List<String> indexDefinitions(String table) {
        return jdbc.queryForList(
                "SELECT indexdef FROM pg_indexes WHERE schemaname = 'public' AND tablename = ? ORDER BY indexname",
                String.class, table);
    }

    private List<String> codesIn(String definition) {
        List<String> codes = new ArrayList<>();
        Matcher matcher = Pattern.compile("'([A-Z_]+)'").matcher(definition);
        while (matcher.find()) {
            codes.add(matcher.group(1));
        }
        return codes;
    }

    /** M1: V4 is the only new file (V1 to V3 keep their descriptions, no V5). */
    @Test
    void migrationHistoryEndsWithV4() {
        List<String> history = jdbc.queryForList(
                "SELECT version || ' ' || description || ' ' || success FROM flyway_schema_history ORDER BY installed_rank",
                String.class);

        assertThat(history).containsExactly("1 create users true", "2 create refresh tokens true",
                "3 create categories true", "4 create ledgers true");
    }

    /** M2 */
    @Test
    void ledgersTableMatchesDataModel() {
        assertThat(columns("ledgers")).containsExactlyInAnyOrder(
                "id bigint NOT NULL IDENTITY BY DEFAULT",
                "user_id bigint NOT NULL",
                "category_id bigint NOT NULL",
                "type character varying(20) NOT NULL",
                "amount bigint NOT NULL",
                "ledger_date date NOT NULL",
                "memo character varying(200) NULL",
                "payment_method character varying(30) NULL",
                "created_at timestamp with time zone NOT NULL",
                "updated_at timestamp with time zone NOT NULL");
    }

    /** M2, M5: the owner FK is composite and refers to the unique (id, user_id) of categories. */
    @Test
    void ledgersConstraintsMatchDataModel() {
        assertThat(constraints("ledgers", "p")).hasSize(1).allMatch(def -> def.endsWith(" PRIMARY KEY (id)"));
        assertThat(constraints("ledgers", "f")).containsExactlyInAnyOrder(
                "fk_ledgers_user FOREIGN KEY (user_id) REFERENCES users(id)",
                "fk_ledgers_category FOREIGN KEY (category_id, user_id) REFERENCES categories(id, user_id)");
        assertThat(constraints("ledgers", "u")).isEmpty();
        assertThat(constraintNames("ledgers", "c")).containsExactlyInAnyOrder("ck_ledgers_type", "ck_ledgers_amount");
    }

    /** M2 */
    @Test
    void ledgersIndexesMatchDataModel() {
        assertThat(indexDefinitions("ledgers")).containsExactlyInAnyOrder(
                "CREATE UNIQUE INDEX ledgers_pkey ON public.ledgers USING btree (id)",
                "CREATE INDEX idx_ledgers_user_id_date ON public.ledgers USING btree (user_id, ledger_date DESC, id DESC)",
                "CREATE INDEX idx_ledgers_category_id_user_id ON public.ledgers USING btree (category_id, user_id)");
    }

    /** M2 */
    @Test
    void ledgersTypeCheckListsExactlyTheTwoTypes() {
        String definition = constraints("ledgers", "c").stream().filter(def -> def.startsWith("ck_ledgers_type "))
                .findFirst().orElseThrow(() -> new AssertionError("no ck_ledgers_type"));

        assertThat(codesIn(definition)).containsExactlyInAnyOrder("INCOME", "EXPENSE");
    }

    /** M3 */
    @Test
    void tagsTableMatchesDataModel() {
        assertThat(columns("tags")).containsExactlyInAnyOrder(
                "id bigint NOT NULL IDENTITY BY DEFAULT",
                "user_id bigint NOT NULL",
                "name character varying(20) NOT NULL",
                "created_at timestamp with time zone NOT NULL",
                "updated_at timestamp with time zone NOT NULL");
        assertThat(constraints("tags", "p")).hasSize(1).allMatch(def -> def.endsWith(" PRIMARY KEY (id)"));
        assertThat(constraints("tags", "f")).containsExactly("fk_tags_user FOREIGN KEY (user_id) REFERENCES users(id)");
        assertThat(constraints("tags", "u")).isEmpty();
        assertThat(constraintNames("tags", "c")).containsExactly("ck_tags_name");
        assertThat(indexDefinitions("tags")).containsExactlyInAnyOrder(
                "CREATE UNIQUE INDEX tags_pkey ON public.tags USING btree (id)",
                "CREATE UNIQUE INDEX uk_tags_user_id_lower_name ON public.tags "
                        + "USING btree (user_id, lower((name)::text))");
    }

    /** M4 */
    @Test
    void ledgerTagsTableMatchesDataModel() {
        assertThat(columns("ledger_tags")).containsExactlyInAnyOrder(
                "id bigint NOT NULL IDENTITY BY DEFAULT",
                "ledger_id bigint NOT NULL",
                "tag_id bigint NOT NULL",
                "created_at timestamp with time zone NOT NULL",
                "updated_at timestamp with time zone NOT NULL");
        assertThat(constraints("ledger_tags", "p")).hasSize(1).allMatch(def -> def.endsWith(" PRIMARY KEY (id)"));
        assertThat(constraints("ledger_tags", "f")).containsExactlyInAnyOrder(
                "fk_ledger_tags_ledger FOREIGN KEY (ledger_id) REFERENCES ledgers(id)",
                "fk_ledger_tags_tag FOREIGN KEY (tag_id) REFERENCES tags(id)");
        assertThat(constraints("ledger_tags", "u"))
                .containsExactly("uk_ledger_tags_ledger_id_tag_id UNIQUE (ledger_id, tag_id)");
        assertThat(constraints("ledger_tags", "c")).isEmpty();
        assertThat(indexDefinitions("ledger_tags")).containsExactlyInAnyOrder(
                "CREATE UNIQUE INDEX ledger_tags_pkey ON public.ledger_tags USING btree (id)",
                "CREATE UNIQUE INDEX uk_ledger_tags_ledger_id_tag_id ON public.ledger_tags "
                        + "USING btree (ledger_id, tag_id)",
                "CREATE INDEX idx_ledger_tags_tag_id ON public.ledger_tags USING btree (tag_id)");
    }

    /** M4: no ON DELETE action on any of the new foreign keys (NO ACTION). */
    @Test
    void newForeignKeysUseNoActionOnDelete() {
        List<String> notDefault = jdbc.queryForList("""
                SELECT conname FROM pg_constraint
                WHERE contype = 'f' AND conrelid IN ('ledgers'::regclass, 'tags'::regclass, 'ledger_tags'::regclass)
                  AND confdeltype <> 'a'
                """, String.class);

        assertThat(notDefault).isEmpty();
    }

    /** M5: the composite FK rejects a category of another member. */
    @Test
    void ledgerOfAnotherMembersCategoryIsRejectedByTheCompositeForeignKey() throws Exception {
        Member owner = newMember();
        Member other = newMember();
        long othersCategory = idOf(other.id(), "EXPENSE", "식비");
        long ownCategory = idOf(owner.id(), "EXPENSE", "식비");

        long accepted = insertLedger(owner.id(), ownCategory, "EXPENSE", 1000, "2026-12-01", null, null);

        assertThat(accepted).isPositive();
        assertThatThrownBy(() -> insertLedger(owner.id(), othersCategory, "EXPENSE", 1000, "2026-12-01", null, null))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("fk_ledgers_category");
        assertThat(ledgerCountOf(owner.id())).isEqualTo(1);
    }

    /** M5: a category that does not exist is rejected by the same constraint. */
    @Test
    void ledgerOfAMissingCategoryIsRejectedByTheCompositeForeignKey() throws Exception {
        Member member = newMember();

        assertThatThrownBy(() -> insertLedger(member.id(), 999_999_999L, "EXPENSE", 1000, "2026-12-01", null, null))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("fk_ledgers_category");
    }

    /** M2: type CHECK and the amount CHECK edges (1 and 10,000,000,000 pass, 0 and 10,000,000,001 fail). */
    @Test
    void ledgerChecksRejectValuesOutsideTheLimits() throws Exception {
        Member member = newMember();
        long category = idOf(member.id(), "EXPENSE", "식비");

        insertLedger(member.id(), category, "EXPENSE", 1, "2026-12-01", null, null);
        insertLedger(member.id(), category, "INCOME", 10_000_000_000L, "2026-12-01", null, null);

        assertThatThrownBy(() -> insertLedger(member.id(), category, "EXPENSE", 0, "2026-12-01", null, null))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_ledgers_amount");
        assertThatThrownBy(() -> insertLedger(member.id(), category, "EXPENSE", 10_000_000_001L, "2026-12-01", null, null))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_ledgers_amount");
        assertThatThrownBy(() -> insertLedger(member.id(), category, "SAVING", 1000, "2026-12-01", null, null))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_ledgers_type");
        assertThat(ledgerCountOf(member.id())).isEqualTo(2);
    }

    /** M3: ck_tags_name allows 1 to 20 Hangul syllables, letters and digits only. */
    @Test
    void tagNameCheckRejectsInvalidNames() throws Exception {
        Member member = newMember();

        insertTag(member.id(), "점심");
        insertTag(member.id(), "A1");
        insertTag(member.id(), "가".repeat(20));

        for (String invalid : List.of("", "a b", "ㅋㅋ", "a_b")) {
            assertThatThrownBy(() -> insertTag(member.id(), invalid))
                    .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("ck_tags_name");
        }
        // 21 characters never reach the CHECK: the VARCHAR(20) column (data model section 5) rejects them first
        assertThatThrownBy(() -> insertTag(member.id(), "가".repeat(21)))
                .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("value too long");
        assertThat(tagCountOf(member.id())).isEqualTo(3);
    }

    /** M3: the same name in another letter case is the same tag of a member, not of another member. */
    @Test
    void tagNameIsUniqueIgnoringCaseWithinAMemberOnly() throws Exception {
        Member member = newMember();
        Member other = newMember();
        insertTag(member.id(), "Lunch");

        assertThatThrownBy(() -> insertTag(member.id(), "lunch"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_tags_user_id_lower_name");
        insertTag(other.id(), "lunch");

        assertThat(tagNamesOf(member.id())).containsExactly("Lunch");
        assertThat(tagNamesOf(other.id())).containsExactly("lunch");
    }

    /** M4: a tag is linked to a ledger once. */
    @Test
    void sameTagCannotBeLinkedToALedgerTwice() throws Exception {
        Member member = newMember();
        long ledger = insertLedger(member.id(), idOf(member.id(), "EXPENSE", "식비"), "EXPENSE", 1000,
                "2026-12-01", null, null);
        long tag = insertTag(member.id(), "점심");
        insertLink(ledger, tag, OLD_LINK_EPOCH);

        assertThatThrownBy(() -> insertLink(ledger, tag, OLD_LINK_EPOCH))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uk_ledger_tags_ledger_id_tag_id");
        assertThat(linkCountOf(ledger)).isEqualTo(1);
    }

    /** M2: memo and payment method are stored as given (nullable columns). */
    @Test
    void nullableColumnsAcceptNull() throws Exception {
        Member member = newMember();
        long id = insertLedger(member.id(), idOf(member.id(), "EXPENSE", "식비"), "EXPENSE", 1000,
                LocalDate.of(2026, 12, 1).toString(), null, null);

        assertThat(jdbc.queryForObject("SELECT memo IS NULL AND payment_method IS NULL FROM ledgers WHERE id = ?",
                Boolean.class, id)).isTrue();
    }
}
