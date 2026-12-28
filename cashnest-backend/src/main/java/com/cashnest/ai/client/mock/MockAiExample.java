package com.cashnest.ai.client.mock;

import com.cashnest.ai.domain.AiFeature;

/** 모의 구현이 돌려줄 기능별 고정 예시. 기능 topic이 Bean 하나로 등록한다. */
public interface MockAiExample {

    AiFeature feature();

    Object result();
}
