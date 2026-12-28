package com.cashnest.ai.client;

import com.cashnest.ai.domain.AiFeature;
import java.util.List;

/** AI 호출 1번의 입력. 회원을 식별하는 값을 두지 않는다. */
public record AiRequest<T>(AiFeature feature, String systemPrompt, String userText, List<AiImage> images,
                           Class<T> resultType) {
}
