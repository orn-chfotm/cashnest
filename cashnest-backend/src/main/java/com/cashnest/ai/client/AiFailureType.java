package com.cashnest.ai.client;

/** AI 호출의 실패 종류. */
public enum AiFailureType {
    TIMEOUT,
    PROVIDER_ERROR,
    CONTEXT_EXCEEDED,
    TRUNCATED,
    FILTERED,
    INVALID_FORMAT,
    EMPTY
}
