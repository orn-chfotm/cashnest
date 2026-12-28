package com.cashnest.ai.config;

import com.cashnest.ai.domain.AiFeature;
import java.util.Locale;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** 기능별 기간 한도 설정({@code cashnest.ai.limits.*}). 값이 없거나 음수인 기능이 있으면 기동에 실패한다. */
@ConfigurationProperties("cashnest.ai")
public record AiLimitProperties(Map<AiFeature, Integer> limits) {

    public AiLimitProperties {
        for (AiFeature feature : AiFeature.values()) {
            Integer limit = limits == null ? null : limits.get(feature);
            if (limit == null || limit < 0) {
                String key = "cashnest.ai.limits." + feature.name().toLowerCase(Locale.ROOT).replace('_', '-');
                throw new IllegalArgumentException(key + " 값은 0 이상이어야 합니다. 현재 값: " + limit);
            }
        }
        limits = Map.copyOf(limits);
    }
}
