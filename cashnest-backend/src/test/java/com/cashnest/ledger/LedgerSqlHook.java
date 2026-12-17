package com.cashnest.ledger;

import java.util.Locale;
import org.hibernate.resource.jdbc.spi.StatementInspector;

/**
 * Test double that runs one action right before Hibernate executes the first SQL statement starting with a prefix.
 * The action runs on another connection (autocommit), so its change is committed before the statement executes.
 * It builds two races without threads: "a category is deleted after the service found it" (L7) and "a tag with the
 * same lower(name) was created after the service looked for it" (G6). Registered through
 * {@code spring.jpa.properties.hibernate.session_factory.statement_inspector} in {@link LedgerApiTestSupport}.
 */
public class LedgerSqlHook implements StatementInspector {

    private static volatile String prefix;
    private static volatile Runnable action;
    private static volatile boolean fired;

    /** The next statement whose lower-cased text starts with {@code sqlPrefix} triggers the action once. */
    public static void arm(String sqlPrefix, Runnable onStatement) {
        fired = false;
        action = onStatement;
        prefix = sqlPrefix.toLowerCase(Locale.ROOT);
    }

    public static void disarm() {
        prefix = null;
        action = null;
    }

    public static boolean fired() {
        return fired;
    }

    @Override
    public String inspect(String sql) {
        String expected = prefix;
        Runnable toRun = action;
        if (expected != null && toRun != null && sql.toLowerCase(Locale.ROOT).startsWith(expected)) {
            disarm();
            fired = true;
            toRun.run();
        }
        return sql;
    }
}
