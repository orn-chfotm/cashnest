package com.cashnest.upload.domain;

/** 후보의 필드 하나에서 난 오류. */
public record CandidateError(String field, String reason) {
}
