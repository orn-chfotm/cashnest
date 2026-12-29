package com.cashnest.upload.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/** 업로드 설정을 Bean으로 등록한다. */
@Configuration
@EnableConfigurationProperties(UploadProperties.class)
public class UploadConfig {
}
