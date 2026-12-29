package com.cashnest.upload.repository;

import com.cashnest.upload.domain.UploadStatus;
import java.time.Instant;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class UploadQueryRepositoryImpl implements UploadQueryRepository {

    @Override
    public long deleteReady(Long userId, Long uploadId, Instant now) {
        return 0;
    }

    @Override
    public Optional<UploadStatus> findStatus(Long userId, Long uploadId, Instant now) {
        return Optional.empty();
    }
}
