package com.cashnest.ledger;

import java.util.Locale;
import org.hibernate.resource.jdbc.spi.StatementInspector;

/**
 * Hibernate가 특정 접두사로 시작하는 첫 SQL 문을 실행하기 직전에 동작 하나를 실행하는 테스트 대역.
 * 동작은 다른 연결(autocommit)에서 실행되므로 그 변경은 문장이 실행되기 전에 커밋된다.
 * 스레드 없이 두 가지 경쟁 상황을 만든다: "service가 카테고리를 찾은 뒤 삭제됨"(L7)과 "service가 찾아본 뒤
 * lower(name)이 같은 태그가 만들어짐"(G6). {@link LedgerApiTestSupport}의
 * {@code spring.jpa.properties.hibernate.session_factory.statement_inspector}로 등록한다.
 */
public class LedgerSqlHook implements StatementInspector {

    private static volatile String prefix;
    private static volatile Runnable action;
    private static volatile boolean fired;

    /** 소문자로 바꾼 내용이 {@code sqlPrefix}로 시작하는 다음 SQL 문이 동작을 한 번 실행시킨다. */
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
     * JdbcTemplate은 현재 스레드에 묶인 트랜잭션에 참여하므로, 요청 스레드에서 실행하면 동작이 경쟁해야 할
     * 바로 그 트랜잭션 안에서 실행된다. 새 스레드에는 트랜잭션이 없다. 그 문장은 풀의 다른 연결을 autocommit
     * 모드로 쓰고 스레드가 끝날 때 커밋된다.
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
