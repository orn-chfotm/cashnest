package com.cashnest.ledger.dto;

import com.cashnest.category.domain.CategoryType;
import io.swagger.v3.oas.annotations.media.Schema;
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

/** GET /api/ledgers의 조회 조건. 주지 않은 값은 null이다(page, size, sort는 기본값을 쓴다). */
public record LedgerSearchCondition(
        @Schema(description = "조회 시작일(yyyy-MM-dd, 포함). 없으면 제한하지 않는다.", example = "2026-12-01")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @SearchDate LocalDate from,

        @Schema(description = "조회 종료일(yyyy-MM-dd, 포함). 없으면 제한하지 않는다.", example = "2026-12-31")
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) @SearchDate LocalDate to,

        @Schema(example = "EXPENSE")
        CategoryType type,

        @Schema(description = "카테고리 id. 다른 회원의 id면 결과가 없다.", example = "1")
        Long categoryId,

        @Schema(description = "태그 id(하나). 다른 회원의 id면 결과가 없다.", example = "3")
        Long tagId,

        @Schema(description = "메모에서 찾을 검색어. 대소문자를 무시하고 부분 일치하며 %와 _도 글자 그대로 찾는다.", example = "점심")
        @Size(max = 50, message = "검색어는 {max}자 이하로 입력해주세요.")
        String keyword,

        @Schema(description = "페이지 번호(0부터). 없으면 0이다.", example = "0")
        @Min(value = 0, message = "페이지는 0 이상이어야 합니다.")
        Integer page,

        @Schema(description = "페이지 크기. 없으면 20이고 100보다 크면 100으로 처리한다.", example = "20")
        @Min(value = 1, message = "페이지 크기는 1 이상이어야 합니다.")
        Integer size,

        @Schema(description = "정렬(필드,방향). 필드는 ledgerDate 또는 amount, 방향은 asc 또는 desc이며 여러 개를 줄 수 있다. 없으면 ledgerDate,desc다.",
                example = "ledgerDate,desc")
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
