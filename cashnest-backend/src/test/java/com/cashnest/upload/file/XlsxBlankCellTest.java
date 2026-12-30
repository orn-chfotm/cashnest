package com.cashnest.upload.file;

import static com.cashnest.upload.file.UploadFileFixtures.headerXmlRow;
import static com.cashnest.upload.file.UploadFileFixtures.inlineCell;
import static com.cashnest.upload.file.UploadFileFixtures.readAs;
import static com.cashnest.upload.file.UploadFileFixtures.rejected;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfRows;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfSheetData;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** 엑셀의 공백만 있는 셀은 칸을 만들지 않는다. */
class XlsxBlankCellTest {

    private static final String HEADER_ROW = "<row r=\"1\">" + inlineCell("A1", "가") + "</row>";

    @Test
    @DisplayName("값 뒤의 공백 셀은 칸을 만들지 않는다. 마지막 열(XFD)도 같다")
    void trailingBlankCellsDoNotCreateColumns() {
        String row = "<row r=\"2\">" + inlineCell("A2", "가맹점") + inlineCell("B2", "1000")
                + inlineCell("C2", " ") + inlineCell("XFD2", " \u3000 ") + "</row>";

        assertThat(cellsOfSecondRow(row)).containsExactly("가맹점", "1000");
    }

    @Test
    @DisplayName("값 사이의 공백 셀은 빈 칸이 된다")
    void blankCellsBetweenValuesBecomeEmpty() {
        String row = "<row r=\"2\">" + inlineCell("A2", "a") + inlineCell("B2", " ") + inlineCell("C2", "c") + "</row>";

        assertThat(cellsOfSecondRow(row)).containsExactly("a", "", "c");
    }

    @Test
    @DisplayName("공유 문자열의 공백 셀도 칸을 만들지 않는다")
    void blankSharedStringCellsDoNotCreateColumns() {
        byte[] file = xlsxOfRows(List.of(new String[] {"가"}, new String[] {"a", " ", "c", "  "}));

        assertThat(readAs(SpreadsheetContent.class, "a.xlsx", file).rows().get(1).cells())
                .containsExactly("a", "", "c");
    }

    @Test
    @DisplayName("공백 셀만 있는 행은 행이 아니다")
    void blankOnlyRowsAreDropped() {
        String rows = "<row r=\"2\">" + inlineCell("A2", " ") + inlineCell("XFD2", " ") + "</row>"
                + "<row r=\"3\">" + inlineCell("B3", "  ") + "</row>";

        rejected("a.xlsx", xlsxOfSheetData(HEADER_ROW + rows), "UPLOAD_NO_ROWS");
    }

    @Test
    @DisplayName("저장값 없는 수식이 있는 행은 다른 셀이 공백뿐이어도 남고 공백 셀은 칸을 만들지 않는다")
    void unsavedFormulaRowIsKeptWithoutBlankColumns() {
        String row = "<row r=\"2\"><c r=\"A2\"><f>1+1</f></c>" + inlineCell("XFD2", " ") + "</row>";

        assertThat(readAs(SpreadsheetContent.class, "a.xlsx", xlsxOfSheetData(HEADER_ROW + row)).rows())
                .containsExactly(new SheetRow(1, List.of("가")), new SheetRow(2, List.of()));
    }

    @Test
    @DisplayName("저장값 없는 수식 셀과 공백 셀이 섞인 템플릿 행은 계속 오류 행이다")
    void unsavedFormulaRowStaysAnErrorRow() {
        String row = "<row r=\"2\">" + inlineCell("A2", "2026-12-01") + inlineCell("B2", "지출")
                + "<c r=\"C2\"><f>1+1</f></c>" + inlineCell("D2", "식비") + inlineCell("E2", " ") + "</row>";

        TemplateContent content = readAs(TemplateContent.class, "a.xlsx", xlsxOfSheetData(headerXmlRow() + row));

        assertThat(content.rows()).singleElement().satisfies(read -> {
            assertThat(read.amount()).isNull();
            assertThat(read.errors()).extracting(RowError::field).containsExactly("amount");
        });
    }

    private static List<String> cellsOfSecondRow(String row) {
        return readAs(SpreadsheetContent.class, "a.xlsx", xlsxOfSheetData(HEADER_ROW + row)).rows().get(1).cells();
    }
}
