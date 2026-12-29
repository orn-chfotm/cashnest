package com.cashnest.upload.dto;

import com.cashnest.upload.domain.UploadSourceType;
import java.time.LocalDate;

/** 업로드의 예약 정보. {@code usagePeriodStart}는 돌려줄 예약이 없으면 null이다. */
public record UploadReservation(Long userId, UploadSourceType sourceType, LocalDate usagePeriodStart) {
}
