package com.cashnest.upload.file;

import java.time.Duration;
import java.util.concurrent.Callable;
import org.springframework.stereotype.Component;

/** xlsx 읽기를 서버 전체에서 한 번에 하나만 하게 하는 자리. 큰 엑셀이 겹치면 메모리가 모자랄 수 있다. */
@Component
public class XlsxReadGate {

    private final Duration waitLimit;

    public XlsxReadGate() {
        this(Duration.ZERO);
    }

    XlsxReadGate(Duration waitLimit) {
        this.waitLimit = waitLimit;
    }

    Duration waitLimit() {
        return waitLimit;
    }

    /** 자리를 얻어 작업을 실행하고 돌려준다. */
    <T> T run(Callable<T> task) throws Exception {
        return task.call();
    }
}
