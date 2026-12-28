package com.cashnest.ai.config;

import com.cashnest.ai.domain.AiFeature;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 기능별 기간 한도 설정({@code cashnest.ai.limits.*}). */
@ConfigurationProperties("cashnest.ai")
public record AiLimitProperties(Map<AiFeature, Integer> limits) {
}
