package com.cashnest.upload.file;

import static com.cashnest.upload.file.UploadFileFixtures.HEADER;
import static com.cashnest.upload.file.UploadFileFixtures.headerXmlRow;
import static com.cashnest.upload.file.UploadFileFixtures.inlineCell;
import static com.cashnest.upload.file.UploadFileFixtures.readAs;
import static com.cashnest.upload.file.UploadFileFixtures.rejected;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfSheetData;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import org.junit.jupiter.api.Test;

/** {@code row} 안에 {@code row}가 있는 비정상 시트는 읽지 않는다. 모두 가상 데이터다. */
class XlsxNestedRowTest {

    @Test
    void rejectsNestedRowWithRowNumber() {
        String sheetData = headerXmlRow()
                + "<row r=\"2\">" + inlineCell("A2", "2026-12-01")
                + "<row r=\"3\">" + inlineCell("A3", "2026-12-02") + "</row>"
                + "</row>";

        rejected("a.xlsx", xlsxOfSheetData(sheetData), "UPLOAD_FILE_UNREADABLE");
    }

    @Test
    void rejectsNestedRowWithoutRowNumber() {
        String sheetData = headerXmlRow()
                + "<row>" + cell("2026-12-01")
                + "<row>" + cell("2026-12-02") + "</row>"
                + "</row>";

        rejected("a.xlsx", xlsxOfSheetData(sheetData), "UPLOAD_FILE_UNREADABLE");
    }

    // 안쪽 행이 비어 있으면 같은 행 번호가 두 번 나오지 않지만 중첩이므로 거절한다
    @Test
    void rejectsEmptyNestedRow() {
        String sheetData = headerXmlRow()
                + "<row r=\"2\">" + inlineCell("A2", "2026-12-01") + "<row r=\"3\"/></row>"
                + "<row r=\"4\">" + inlineCell("A4", "2026-12-02") + "</row>";

        rejected("a.xlsx", xlsxOfSheetData(sheetData), "UPLOAD_FILE_UNREADABLE");
    }

    // 행과 셀에 r이 모두 없는 정상 파일은 순서대로 번호를 매겨 읽는다
    @Test
    void readsSiblingRowsWithoutRowNumber() {
        StringBuilder sheetData = new StringBuilder("<row>");
        for (String name : HEADER.split(",")) {
            sheetData.append(cell(name));
        }
        sheetData.append("</row>")
                .append("<row>").append(cell("2026-12-01")).append("</row>")
                .append("<row>").append(cell("2026-12-02")).append("</row>");

        TemplateContent content = readAs(TemplateContent.class, "a.xlsx", xlsxOfSheetData(sheetData.toString()));

        assertThat(content.rows())
                .extracting(TemplateRow::rowNumber, row -> row.ledgerDate().toString())
                .containsExactly(tuple(2, "2026-12-01"), tuple(3, "2026-12-02"));
    }

    private static String cell(String value) {
        return "<c t=\"inlineStr\"><is><t>" + value + "</t></is></c>";
    }
}
