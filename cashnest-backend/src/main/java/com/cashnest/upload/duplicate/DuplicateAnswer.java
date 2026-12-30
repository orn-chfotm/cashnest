package com.cashnest.upload.duplicate;

import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Objects;

/** 중복 확인 AI 호출의 응답. AI가 빠뜨리거나 비운 값은 확인하지 못한 것으로 다룬다. */
public record DuplicateAnswer(List<PairAnswer> answers) {

    public DuplicateAnswer {
        answers = answers == null ? List.of() : answers.stream().filter(Objects::nonNull).toList();
    }

    /** 쌍 하나의 판단. */
    @JsonPropertyOrder({"pair", "suspected", "reason"})
    public record PairAnswer(Integer pair, Boolean suspected, @Schema(nullable = true) String reason) {
    }
}
