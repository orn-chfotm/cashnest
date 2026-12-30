package com.cashnest.upload.file;

import static com.cashnest.upload.file.UploadFileFixtures.HEADER;
import static com.cashnest.upload.file.UploadFileFixtures.headerXmlRow;
import static com.cashnest.upload.file.UploadFileFixtures.inlineCell;
import static com.cashnest.upload.file.UploadFileFixtures.readAs;
import static com.cashnest.upload.file.UploadFileFixtures.rejected;
import static com.cashnest.upload.file.UploadFileFixtures.sheetXml;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfSheetData;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxWithSheetXml;
import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.global.error.exception.ApplicationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 엑셀과 CSV는 값이 있는 칸이 100번째 열까지만 있어야 한다. 100번째 열은 CV, 101번째 열은 CW다. */
class UploadColumnLimitTest {

    private static final String CODE = "UPLOAD_COLUMN_LIMIT_EXCEEDED";
    private static final String ROW_CODE = "UPLOAD_ROW_LIMIT_EXCEEDED";
    private static final String HEADER_ROW = "<row r=\"1\">" + inlineCell("A1", "가") + "</row>";

    // ---- 경계 ----

    @Test
    @DisplayName("엑셀의 100번째 열 값은 허용한다")
    void xlsxAcceptsTheHundredthColumn() {
        byte[] file = xlsxOfSheetData(HEADER_ROW + "<row r=\"2\">" + inlineCell("CV2", "값") + "</row>");

        assertThat(readAs(SpreadsheetContent.class, "a.xlsx", file).rows().get(1).cells())
                .hasSize(100)
                .endsWith("값");
    }

    @Test
    @DisplayName("CSV의 100번째 열 값은 허용한다")
    void csvAcceptsTheHundredthColumn() {
        byte[] file = utf8("가\n" + ",".repeat(99) + "값\n");

        assertThat(readAs(SpreadsheetContent.class, "a.csv", file).rows().get(1).cells())
                .hasSize(100)
                .endsWith("값");
    }

    @Test
    @DisplayName("엑셀의 101번째 열에 값이 있으면 거절하고 정한 상태와 메시지를 준다")
    void xlsxRejectsTheHundredAndFirstColumn() {
        byte[] file = xlsxOfSheetData(HEADER_ROW + "<row r=\"2\">" + inlineCell("CW2", "값") + "</row>");

        ApplicationException exception = rejected("a.xlsx", file, CODE);

        assertThat(exception.getExceptionCode().getHttpStatus().value()).isEqualTo(400);
        assertThat(exception.getMessage())
                .isEqualTo("열은 100개까지 올릴 수 있습니다. 필요한 열만 남겨 다시 올려주세요.");
    }

    @Test
    @DisplayName("CSV의 101번째 열에 값이 있으면 거절한다")
    void csvRejectsTheHundredAndFirstColumn() {
        rejected("a.csv", utf8("가\n" + ",".repeat(100) + "값\n"), CODE);
    }

    @Test
    @DisplayName("셀 주소가 없는 엑셀도 101번째 값이 있으면 거절한다")
    void xlsxWithoutReferencesRejectsTheHundredAndFirstColumn() {
        String cell = "<c t=\"inlineStr\"><is><t>값</t></is></c>";
        byte[] file = xlsxOfSheetData(HEADER_ROW + "<row r=\"2\">" + cell.repeat(101) + "</row>");

        rejected("a.xlsx", file, CODE);
    }

    // ---- 템플릿 ----

    @Test
    @DisplayName("템플릿 머리글 뒤쪽의 101번째 열에 값이 있으면 거절한다(엑셀)")
    void xlsxTemplateHeaderWithAFarValueIsRejected() {
        String header = headerXmlRow().replace("</row>", inlineCell("CW1", "비고") + "</row>");
        String data = "<row r=\"2\">" + inlineCell("A2", "2026-12-01") + "</row>";

        rejected("a.xlsx", xlsxOfSheetData(header + data), CODE);
    }

    @Test
    @DisplayName("템플릿 머리글 뒤쪽의 101번째 열에 값이 있으면 거절한다(CSV)")
    void csvTemplateHeaderWithAFarValueIsRejected() {
        String header = HEADER + ",".repeat(95) + "비고";

        rejected("a.csv", utf8(header + "\n2026-12-01,지출,1000,식비,,\n"), CODE);
    }

    @Test
    @DisplayName("템플릿 데이터 행의 101번째 열에 값이 있으면 거절한다")
    void templateDataRowWithAFarValueIsRejected() {
        String row = "<row r=\"2\">" + inlineCell("A2", "2026-12-01") + inlineCell("CW2", "값") + "</row>";

        rejected("a.xlsx", xlsxOfSheetData(headerXmlRow() + row), CODE);
        rejected("a.csv", utf8(HEADER + "\n2026-12-01,지출,1000,식비,," + ",".repeat(95) + "값\n"), CODE);
    }

    // ---- 공백과 저장값 없는 수식 ----

    @Test
    @DisplayName("CSV의 101번째 이후가 모두 공백이면 거절하지 않고 100칸 이하로 읽는다")
    void csvBlankColumnsBeyondTheLimitAreNotKept() {
        String blanks = ", \u3000 ".repeat(150);
        byte[] file = utf8("가,나" + blanks + "\n다,라" + blanks + "\n");

        assertThat(readAs(SpreadsheetContent.class, "a.csv", file).rows())
                .hasSize(2)
                .allSatisfy(row -> assertThat(row.cells()).hasSizeLessThanOrEqualTo(100))
                .first()
                .satisfies(row -> assertThat(row.cells()).startsWith("가", "나"));
    }

    @Test
    @DisplayName("CSV 템플릿의 101번째 이후가 모두 공백이면 템플릿으로 읽는다")
    void csvTemplateWithBlankColumnsBeyondTheLimitIsStillATemplate() {
        String blanks = ",".repeat(150);
        byte[] file = utf8(HEADER + blanks + "\n2026-12-01,지출,1000,식비,," + blanks + "\n");

        assertThat(readAs(TemplateContent.class, "a.csv", file).rows()).hasSize(1);
    }

    @Test
    @DisplayName("엑셀의 101번째 이후가 공백 셀과 저장값 없는 수식뿐이면 거절하지 않는다")
    void xlsxBlankAndUnsavedFormulaCellsBeyondTheLimitAreNotCounted() {
        String row = "<row r=\"2\">" + inlineCell("A2", "값") + inlineCell("CW2", " \u3000 ")
                + "<c r=\"CX2\"><f>1+1</f></c>" + inlineCell("XFD2", " ") + "</row>";

        assertThat(readAs(SpreadsheetContent.class, "a.xlsx", xlsxOfSheetData(HEADER_ROW + row)).rows().get(1).cells())
                .containsExactly("값");
    }

    // ---- 도중에 멈춤 ----

    @Test
    @DisplayName("엑셀은 101번째 값을 만난 셀에서 멈춰 뒤의 깨진 내용을 읽지 않는다")
    void xlsxStopsAtTheCell() {
        String xml = sheetXml(HEADER_ROW + "<row r=\"2\">" + inlineCell("CW2", "값") + "<<<");

        rejected("a.xlsx", xlsxWithSheetXml(xml), CODE);
    }

    @Test
    @DisplayName("CSV는 101번째 값이 있는 행에서 멈춰 뒤의 깨진 내용을 읽지 않는다")
    void csvStopsAtTheRow() {
        rejected("a.csv", utf8("가\n" + ",".repeat(100) + "값\n\"닫히지 않음"), CODE);
    }

    // ---- 행 수 제한과의 순서 ----

    @ParameterizedTest
    @ValueSource(strings = {"a.csv", "a.xlsx"})
    @DisplayName("열 제한을 행 수 제한보다 먼저 만나면 열 제한 오류다")
    void columnLimitMetFirstWins(String fileName) {
        rejected(fileName, table(fileName, 2, 1100), CODE);
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.csv", "a.xlsx"})
    @DisplayName("행 수 제한을 열 제한보다 먼저 만나면 행 수 제한 오류다")
    void rowLimitMetFirstWins(String fileName) {
        rejected(fileName, table(fileName, 1003, 1100), ROW_CODE);
    }

    // ---- 읽을 수 없는 셀 주소 ----

    @ParameterizedTest
    @ValueSource(strings = {"XFE2", "AAAA2", "2"})
    @DisplayName("16,384열을 넘거나 형식이 틀린 셀 주소는 읽을 수 없는 파일이다")
    void impossibleCellReferencesStayUnreadable(String reference) {
        byte[] file = xlsxOfSheetData(HEADER_ROW + "<row r=\"2\">" + inlineCell(reference, "값") + "</row>");

        rejected("a.xlsx", file, "UPLOAD_FILE_UNREADABLE");
    }

    @Test
    @DisplayName("마지막 열(XFD)의 값은 열 제한 오류다")
    void lastColumnValueIsOverTheLimit() {
        byte[] file = xlsxOfSheetData(HEADER_ROW + "<row r=\"2\">" + inlineCell("XFD2", "값") + "</row>");

        rejected("a.xlsx", file, CODE);
    }

    /** 1행은 머리글이고 {@code wideRow}행만 101번째 열에 값이 있는, {@code lastRow}행짜리 파일. */
    private static byte[] table(String fileName, int wideRow, int lastRow) {
        boolean csv = fileName.endsWith(".csv");
        StringBuilder data = new StringBuilder(csv ? "가\n" : HEADER_ROW);
        for (int r = 2; r <= lastRow; r++) {
            if (csv) {
                data.append(r == wideRow ? ",".repeat(100) + "값" : "값").append('\n');
            } else {
                data.append("<row r=\"").append(r).append("\">")
                        .append(inlineCell((r == wideRow ? "CW" : "A") + r, "값"))
                        .append("</row>");
            }
        }
        return csv ? utf8(data.toString()) : xlsxOfSheetData(data.toString());
    }
}
