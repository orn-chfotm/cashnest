package com.cashnest.ai.client;

/** 외부 AI를 부르는 유일한 통로. 실패는 {@link AiCallException}으로 알린다. */
public interface AiClient {

    <T> T call(AiRequest<T> request);
}
