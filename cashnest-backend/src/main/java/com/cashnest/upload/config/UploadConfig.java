package com.cashnest.upload.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** 업로드 설정을 Bean으로 등록하고 만료 삭제의 주기 실행을 켠다. */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(UploadProperties.class)
public class UploadConfig {
}
