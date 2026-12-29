package com.cashnest.upload.domain;

import java.util.List;

/** 후보의 중복 표시. */
public record CandidateDuplicate(DuplicateStatus status, String reason, int matchCount,
        List<DuplicateMatch> matches) {
}
