package com.cashnest.upload.service;

import com.cashnest.upload.repository.UploadQueryRepository;
import java.time.Clock;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 보관 기간이 지난 업로드 삭제. */
@Component
@RequiredArgsConstructor
public class UploadExpiry {

    private final UploadQueryRepository uploadQueryRepository;
    private final Clock clock;

    /** 보관 기간이 지난 행을 지우고 지운 건수를 돌려준다. 기동 직후 1번, 그 뒤 1시간마다 실행한다. */
    @Scheduled(initialDelay = 0, fixedRate = 1, timeUnit = TimeUnit.HOURS)
    @Transactional
    public int deleteExpired() {
        return (int) uploadQueryRepository.deleteExpired(clock.instant());
    }
}
