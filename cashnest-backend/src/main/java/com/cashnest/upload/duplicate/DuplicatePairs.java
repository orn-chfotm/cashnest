package com.cashnest.upload.duplicate;

import com.cashnest.category.domain.CategoryType;
import com.cashnest.upload.domain.DuplicateMatch;
import com.cashnest.upload.domain.DuplicateSource;
import java.time.LocalDate;
import java.util.List;

/**
 * 후보에서 추린 비교할 쌍. 쌍은 행 수의 제곱까지 늘 수 있으므로 모두 담지 않고, 행마다 전체 수와 앞쪽 상대만 담는다.
 */
public final class DuplicatePairs {

    private final List<Row> rows;

    DuplicatePairs(List<Row> rows) {
        this.rows = rows;
    }

    public boolean isEmpty() {
        return rows.isEmpty();
    }

    /** 비슷한 거래가 있는 행. 행 번호 순서다. */
    List<Row> rows() {
        return rows;
    }

    /**
     * 비슷한 거래가 있는 후보 한 행.
     *
     * @param index 후보 목록에서의 위치
     * @param self  그 행의 값
     * @param total 비슷한 거래의 전체 수
     * @param asked AI에 물을 쌍의 수. {@code nearest}의 앞에서부터다
     * @param nearest 가까운 순서의 상대. 물을 상대와, 그 뒤에 화면에 보일 수만큼만 담는다
     */
    record Row(int index, Item self, int total, int asked, List<Item> nearest) {
    }

    /**
     * 비교하는 거래 하나.
     *
     * @param order 같은 출처 안의 순서. 내 거래는 id, 파일의 행은 행 번호
     */
    record Item(DuplicateSource source, long order, LocalDate ledgerDate, CategoryType type, long amount,
                String memo, String categoryName, String paymentMethod) {

        DuplicateMatch toMatch() {
            Integer rowNumber = source == DuplicateSource.FILE ? (int) order : null;
            return new DuplicateMatch(source, rowNumber, ledgerDate, type, amount, memo, categoryName);
        }
    }
}
