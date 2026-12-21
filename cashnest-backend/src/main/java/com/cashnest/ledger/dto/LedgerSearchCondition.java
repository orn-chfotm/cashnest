package com.cashnest.ledger.dto;

import com.cashnest.category.domain.CategoryType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;

/** Query of GET /api/ledgers. A value that is not given is null (page, size and sort get their defaults). */
public record LedgerSearchCondition(
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @SearchDate LocalDate from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @SearchDate LocalDate to,
        CategoryType type,
        Long categoryId,
        Long tagId,
        @Size(max = 50, message = "검색어는 {max}자 이하로 입력해주세요.")
        String keyword,
        @Min(value = 0, message = "페이지는 0 이상이어야 합니다.")
        Integer page,
        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        Integer size,
        List<String> sort
) {
    private static final int DEFAULT_SIZE = 20;
    private static final int MAX_SIZE = 100;
    private static final Set<String> SORT_FIELDS = Set.of("ledgerDate", "amount");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("ledgerDate"));

    public LedgerSearchCondition {
        keyword = keyword == null || keyword.isBlank() ? null : keyword.strip();
        page = page == null ? 0 : page;
        size = size == null ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
        sort = sort == null ? List.of() : List.copyOf(sort);
    }

    @AssertTrue(message = "시작일은 종료일보다 늦을 수 없습니다.")
    public boolean isDateRangeValid() {
        return from == null || to == null || !from.isAfter(to);
    }

    @AssertTrue(message = "정렬 조건이 올바르지 않습니다.")
    public boolean isSortValid() {
        return parseSort().isPresent();
    }

    /** The page request with the sort given; the repository adds the id desc tiebreak. */
    public Pageable toPageable() {
        return PageRequest.of(page, size, parseSort().orElse(DEFAULT_SORT));
    }

    // sort=<field>[,<asc|desc>] (several allowed). A comma list and repeated parameters both arrive as tokens.
    private Optional<Sort> parseSort() {
        List<Sort.Order> orders = new ArrayList<>();
        boolean directionAllowed = false;
        List<String> tokens = sort.stream().flatMap(raw -> Arrays.stream(raw.split(","))).toList();
        for (String raw : tokens) {
            String token = raw.strip();
            if (token.equalsIgnoreCase("asc") || token.equalsIgnoreCase("desc")) {
                if (!directionAllowed) {
                    return Optional.empty();
                }
                Sort.Order last = orders.removeLast();
                orders.add(new Sort.Order(Sort.Direction.fromString(token), last.getProperty()));
                directionAllowed = false;
            } else if (SORT_FIELDS.contains(token)) {
                orders.add(Sort.Order.asc(token));
                directionAllowed = true;
            } else {
                return Optional.empty();
            }
        }
        return Optional.of(orders.isEmpty() ? DEFAULT_SORT : Sort.by(orders));
    }
}
