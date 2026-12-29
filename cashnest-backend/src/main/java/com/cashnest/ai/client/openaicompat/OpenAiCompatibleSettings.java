package com.cashnest.ai.client.openaicompat;

import java.net.Proxy;
import java.time.Duration;

/**
 * OpenAI 형식 호출에 방식마다 다르게 넘기는 값.
 *
 * @param reasoningEffort 요청에 넣지 않으면 {@code null}
 * @param proxy 지정하지 않으면 {@code null}
 */
public record OpenAiCompatibleSettings(String baseUrl, String apiKey, String textModel, String visionModel,
                                       Double temperature, Duration timeout, String reasoningEffort, Proxy proxy) {

    // record 기본 toString은 키를 그대로 드러낸다
    @Override
    public String toString() {
        return "OpenAiCompatibleSettings[baseUrl=" + baseUrl + ", textModel=" + textModel + ", visionModel="
                + visionModel + ", temperature=" + temperature + ", timeout=" + timeout + ", reasoningEffort="
                + reasoningEffort + "]";
    }
}
