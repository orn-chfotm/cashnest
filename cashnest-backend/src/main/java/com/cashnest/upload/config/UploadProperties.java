package com.cashnest.upload.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** 업로드 실행기와 엑셀 읽기 설정({@code cashnest.upload.*}). 1 미만이면 기동이 실패한다. */
@ConfigurationProperties("cashnest.upload")
public record UploadProperties(@DefaultValue("1") int concurrency, @DefaultValue("10") int queueCapacity,
                               @DefaultValue("1") int xlsxReadConcurrency) {

    public UploadProperties {
        if (concurrency < 1 || queueCapacity < 1 || xlsxReadConcurrency < 1) {
            throw new IllegalArgumentException(
                    "cashnest.upload.concurrency, queue-capacity, xlsx-read-concurrency는 1 이상이어야 한다");
        }
    }
}
