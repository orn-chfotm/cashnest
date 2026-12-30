package com.cashnest.upload.extract;

import static com.cashnest.upload.file.UploadFileFixtures.HEADER;
import static com.cashnest.upload.file.UploadFileFixtures.readAs;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfRows;
import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.upload.file.SheetRow;
import com.cashnest.upload.file.SpreadsheetContent;
import com.cashnest.upload.file.TemplateContent;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 공백 셀이 후보 결과와 AI 요청에 주는 영향. */
class BlankCellEffectTest {

    private static final List<String[]> CLEAN = List.of(
            new String[] {"이용일", "금액", "가맹점", "성명"},
            new String[] {"2026-12-01", "1000", null, "홍길동"},
            new String[] {"2026-12-02", "2000", "행복식당"});

    // CLEAN의 빈 자리와 뒤에 공백 셀을 채운 것
    private static final List<String[]> BLANKS = List.of(
            new String[] {"이용일", "금액", "가맹점", "성명", " "},
            new String[] {"2026-12-01", "1000", " ", "홍길동", "  ", " "},
            new String[] {"2026-12-02", "2000", "행복식당", " ", " "});

    @Test
    @DisplayName("템플릿의 행은 공백 셀이 있어도 같다")
    void templateRowsAreUnchanged() {
        List<String[]> clean = List.of(HEADER.split(","), new String[] {"2026-12-01", "지출", "1000", "식비"});
        List<String[]> blanks = List.of((HEADER + ", , ").split(","),
                new String[] {"2026-12-01", "지출", "1000", "식비", " ", " ", " "});

        assertThat(readAs(TemplateContent.class, "a.xlsx", xlsxOfRows(blanks)).rows())
                .isEqualTo(readAs(TemplateContent.class, "a.xlsx", xlsxOfRows(clean)).rows());
    }

    @Test
    @DisplayName("AI에 보내는 앞쪽 행은 공백 셀이 있어도 같다")
    void columnSampleIsUnchanged() {
        assertThat(ColumnSample.of(rows(BLANKS))).isEqualTo(ColumnSample.of(rows(CLEAN)));
    }

    @Test
    @DisplayName("값이 있는 열을 고르면 후보는 공백 셀이 있어도 같다")
    void candidatesAreUnchanged() {
        ColumnsAnswer answer = memoColumn("C");

        assertThat(SpreadsheetTable.read(rows(BLANKS), 3, answer))
                .isPresent()
                .isEqualTo(SpreadsheetTable.read(rows(CLEAN), 3, answer));
    }

    @Test
    @DisplayName("표의 폭은 가장 긴 행의 칸 수다. 어느 행에도 칸이 없는 열을 고르면 알아보지 못한다")
    void widthIsTheLongestRow() {
        List<SheetRow> narrow = List.of(new SheetRow(1, List.of("이용일", "금액")),
                new SheetRow(2, List.of("2026-12-01", "1000")));
        List<SheetRow> widened = List.of(new SheetRow(1, List.of("이용일", "금액")),
                new SheetRow(2, List.of("2026-12-01", "1000", " ")));

        assertThat(SpreadsheetTable.read(widened, 2, memoColumn("C"))).isPresent();
        assertThat(SpreadsheetTable.read(narrow, 2, memoColumn("C"))).isEmpty();
    }

    private static ColumnsAnswer memoColumn(String letter) {
        return new ColumnsAnswer(1, "A", "B", null, letter, null, "ALL_EXPENSE", null, null, null, null, null);
    }

    private static List<SheetRow> rows(List<String[]> values) {
        return readAs(SpreadsheetContent.class, "a.xlsx", xlsxOfRows(values)).rows();
    }
}
