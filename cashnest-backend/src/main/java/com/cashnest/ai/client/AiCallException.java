package com.cashnest.ai.client;

/**
 * AI 호출 실패를 실행기에 알리는 ai 패키지 내부 예외. 실패 종류만 가지며, 원래 예외의 메시지와 cause는 담지 않는다.
 */
public class AiCallException extends RuntimeException {

    private final AiFailureType failureType;

    public AiCallException(AiFailureType failureType) {
        super(failureType.name());
        this.failureType = failureType;
    }

    public AiFailureType failureType() {
        return failureType;
    }
}
