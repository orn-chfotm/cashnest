package com.cashnest.upload.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** 업로드 실행기 설정({@code cashnest.upload.*}). */
@ConfigurationProperties("cashnest.upload")
public record UploadProperties(@DefaultValue("1") int concurrency, @DefaultValue("10") int queueCapacity) {
}
