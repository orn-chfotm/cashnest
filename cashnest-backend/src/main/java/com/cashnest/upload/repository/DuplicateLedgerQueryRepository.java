package com.cashnest.upload.repository;

import com.cashnest.category.domain.CategoryType;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/** 중복 확인에서 비교할 내 거래 조회. */
public interface DuplicateLedgerQueryRepository {

    /** 사용자의 거래 중 금액이 {@code amounts}에 있고 날짜가 기간 안인 것을 id 오름차순으로 조회한다. */
    List<LedgerRow> findComparable(Long userId, Collection<Long> amounts, LocalDate from, LocalDate to);

    /** 비교에 쓰는 거래의 값. */
    record LedgerRow(Long id, CategoryType type, LocalDate ledgerDate, long amount, String memo, String categoryName,
                     String paymentMethod) {
    }
}
