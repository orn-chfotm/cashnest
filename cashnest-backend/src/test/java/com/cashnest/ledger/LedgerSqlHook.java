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
            runOnAnotherConnection(toRun);
        }
        return sql;
    }

    /**
     * JdbcTemplate joins the transaction bound to the current thread, so on the request thread the action would run
     * inside the very transaction it must race with. A fresh thread has no transaction: its statement uses another
     * pooled connection in autocommit mode and is committed when the thread ends.
     */
    private static void runOnAnotherConnection(Runnable toRun) {
        Throwable[] failure = new Throwable[1];
        Thread thread = new Thread(() -> {
            try {
                toRun.run();
            } catch (Throwable e) {
                failure[0] = e;
            }
        });
        thread.start();
        try {
            thread.join();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
        if (failure[0] != null) {
            throw new IllegalStateException("the SQL hook action failed", failure[0]);
        }
    }
}
