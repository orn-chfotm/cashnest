package com.cashnest.upload;

import com.cashnest.ledger.LedgerSqlHook;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Hibernate가 준비한 SQL을 기록하고, {@link LedgerSqlHook}의 '문장 직전 동작'도 그대로 실행하는 테스트 대역.
 * statement_inspector는 하나만 등록할 수 있어 두 기능을 한 클래스에 둔다.
 */
public class UploadSqlRecorder extends LedgerSqlHook {

    private static final List<String> STATEMENTS = new CopyOnWriteArrayList<>();

    static void clear() {
        STATEMENTS.clear();
    }

    /** 기록한 문장 가운데 categories 테이블을 읽는 SELECT의 수. */
    static long categorySelects() {
        return STATEMENTS.stream()
                .filter(sql -> sql.startsWith("select") && sql.contains(" categories "))
                .count();
    }

    @Override
    public String inspect(String sql) {
        STATEMENTS.add(sql.toLowerCase(Locale.ROOT));
        return super.inspect(sql);
    }
}
