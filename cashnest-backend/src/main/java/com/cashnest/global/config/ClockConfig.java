package com.cashnest.global.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** '오늘'·'이번 달' 계산에 쓰는 Asia/Seoul 기준 Clock을 등록한다. 테스트에서는 이 Bean을 바꿔 시간을 고정한다. */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Asia/Seoul"));
    }
}
