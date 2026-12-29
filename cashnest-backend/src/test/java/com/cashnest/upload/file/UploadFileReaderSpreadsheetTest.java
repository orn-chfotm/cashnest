package com.cashnest.upload.file;

import static com.cashnest.upload.file.UploadFileFixtures.CP949;
import static com.cashnest.upload.file.UploadFileFixtures.HEADER;
import static com.cashnest.upload.file.UploadFileFixtures.concat;
import static com.cashnest.upload.file.UploadFileFixtures.fill;
import static com.cashnest.upload.file.UploadFileFixtures.headerXmlRow;
import static com.cashnest.upload.file.UploadFileFixtures.inlineCell;
import static com.cashnest.upload.file.UploadFileFixtures.lines;
import static com.cashnest.upload.file.UploadFileFixtures.readAs;
import static com.cashnest.upload.file.UploadFileFixtures.rejected;
import static com.cashnest.upload.file.UploadFileFixtures.templateCsv;
import static com.cashnest.upload.file.UploadFileFixtures.templateRows;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static com.cashnest.upload.file.UploadFileFixtures.xlsx;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfRows;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfSheetData;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxWithSheetXml;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.cashnest.category.domain.CategoryType;
import com.cashnest.upload.domain.UploadSourceType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.CellStyle;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class UploadFileReaderSpreadsheetTest {

    // ---- 템플릿 판정과 값 ----

    @Test
    void readsTemplateCsv() {
        TemplateContent content = readAs(TemplateContent.class, "a.csv",
                lines(HEADER, "2026-12-01,지출,\"12,000\",식비,점심,카드", "2026.12.02,수입,3000000,월급,,"));

        assertThat(content.sourceType()).isEqualTo(UploadSourceType.TEMPLATE);
        assertThat(content.rows()).containsExactly(
                new TemplateRow(2, CategoryType.EXPENSE, LocalDate.of(2026, 12, 1), 12000L, "식비", "점심", "카드",
                        List.of()),
                new TemplateRow(3, CategoryType.INCOME, LocalDate.of(2026, 12, 2), 3000000L, "월급", null, null,
                        List.of()));
    }

    @Test
    void readsTemplateXlsxWithDateAndNumberCells() {
        byte[] file = xlsx(workbook -> {
            var sheet = workbook.createSheet("s");
            fill(sheet, List.<String[]>of(HEADER.split(",")));
            CellStyle dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd hh:mm"));
            var row = sheet.createRow(1);
            var date = row.createCell(0);
            date.setCellValue(LocalDateTime.of(2026, 12, 1, 13, 30));
            date.setCellStyle(dateStyle);
            row.createCell(1).setCellValue("지출");
            row.createCell(2).setCellValue(10000000000.0);
            row.createCell(3).setCellValue("식비");
        });

        TemplateContent content = readAs(TemplateContent.class, "A.XLSX", file);

        assertThat(content.rows()).containsExactly(new TemplateRow(2, CategoryType.EXPENSE, LocalDate.of(2026, 12, 1),
                10000000000L, "식비", null, null, List.of()));
    }

    @Test
    void headerMatchIgnoresSurroundingSpacesAndSkipsLeadingBlankRows() {
        TemplateContent content = readAs(TemplateContent.class, "a.CSV",
                lines("", " 날짜 , 유형,금액 ,카테고리,메모,결제수단", "", "2026-12-01,지출,1000,식비,,"));

        assertThat(content.rows()).extracting(TemplateRow::rowNumber).containsExactly(4);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "유형,날짜,금액,카테고리,메모,결제수단",
        "날짜,유형,금액,카테고리,메모",
        "날짜,유형,금액,카테고리,메모,결제수단,잔액",
        "이용일,구분,이용금액,분류,내용,카드"})
    void otherHeaderIsSpreadsheet(String header) {
        SpreadsheetContent content = readAs(SpreadsheetContent.class, "a.csv",
                lines(header, "2026-12-01,지출,1000,식비,점심,카드"));

        assertThat(content.sourceType()).isEqualTo(UploadSourceType.SPREADSHEET);
        assertThat(content.rows()).extracting(SheetRow::rowNumber).containsExactly(1, 2);
    }

    @Test
    void spreadsheetKeepsNonEmptyRowsWithTitleAndEmptyCells() {
        SpreadsheetContent content = readAs(SpreadsheetContent.class, "a.csv",
                lines("12월 이용내역,,", "", "이용일,가맹점,금액", ",,", "2026-12-01,,\"1,000\""));

        assertThat(content.rows()).containsExactly(
                new SheetRow(1, List.of("12월 이용내역", "", "")),
                new SheetRow(3, List.of("이용일", "가맹점", "금액")),
                new SheetRow(5, List.of("2026-12-01", "", "1,000")));
    }

    @Test
    void spreadsheetXlsxFormatsDateAndNumberCellsWithoutExponent() {
        byte[] file = xlsx(workbook -> {
            var sheet = workbook.createSheet("s");
            fill(sheet, List.<String[]>of(new String[] {"이용일", "메모", "금액", "비율"}));
            CellStyle dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat((short) 14);
            var row = sheet.createRow(2);
            var date = row.createCell(0);
            date.setCellValue(LocalDate.of(2026, 12, 1));
            date.setCellStyle(dateStyle);
            row.createCell(2).setCellValue(10000000000.0);
            row.createCell(3).setCellValue(1.5);
        });

        SpreadsheetContent content = readAs(SpreadsheetContent.class, "a.xlsx", file);

        assertThat(content.rows()).containsExactly(
                new SheetRow(1, List.of("이용일", "메모", "금액", "비율")),
                new SheetRow(3, List.of("2026-12-01", "", "10000000000", "1.5")));
    }

    @Test
    void readsOnlyFirstSheet() {
        byte[] file = xlsx(workbook -> {
            fill(workbook.createSheet("first"), templateRows(1));
            fill(workbook.createSheet("second"), templateRows(1500));
        });

        assertThat(readAs(TemplateContent.class, "a.xlsx", file).rows()).hasSize(1);
    }

    // ---- 행의 오류 ----

    @ParameterizedTest
    // 이유 문구가 작은따옴표로 시작하는 행이 있어 quote 문자를 바꾼다
    @CsvSource(delimiter = '|', quoteCharacter = '^', value = {
        "'',지출,1000,식비|ledgerDate|거래일을 입력해주세요.",
        "12월 삼일,지출,1000,식비|ledgerDate|'12월 삼일'은 날짜로 읽을 수 없습니다.",
        "1999-12-31,지출,1000,식비|ledgerDate|거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.",
        "2100-01-01,지출,1000,식비|ledgerDate|거래일은 2000-01-01부터 2099-12-31까지 입력할 수 있습니다.",
        "2026-12-01,'',1000,식비|type|거래 유형을 선택해주세요.",
        "2026-12-01,지출,'',식비|amount|금액을 입력해주세요.",
        "2026-12-01,지출,0,식비|amount|금액은 0원보다 커야 합니다.",
        "2026-12-01,지출,-5000,식비|amount|금액은 0원보다 커야 합니다.",
        "2026-12-01,지출,10000000001,식비|amount|금액은 100억 원 이하로 입력해주세요.",
        "2026-12-01,지출,1000,''|categoryId|카테고리를 선택해주세요.",
    })
    void collectsRowError(String row, String field, String reason) {
        TemplateContent content = readAs(TemplateContent.class, "a.csv",
                lines(HEADER, row.replace("''", "") + ",,"));

        assertThat(content.rows()).singleElement()
                .satisfies(read -> assertThat(read.errors()).containsExactly(new RowError(field, reason)));
    }

    @Test
    void keepsReadableOutOfRangeValuesAndNullsUnreadableOnes() {
        TemplateContent content = readAs(TemplateContent.class, "a.csv",
                lines(HEADER, "1999-12-31,지출,-5000,식비,,", "어제,이체,1.5,식비,,"));

        assertThat(content.rows()).hasSize(2);
        TemplateRow outOfRange = content.rows().get(0);
        assertThat(outOfRange.ledgerDate()).isEqualTo(LocalDate.of(1999, 12, 31));
        assertThat(outOfRange.amount()).isEqualTo(-5000L);
        TemplateRow unreadable = content.rows().get(1);
        assertThat(unreadable.type()).isNull();
        assertThat(unreadable.ledgerDate()).isNull();
        assertThat(unreadable.amount()).isNull();
        assertThat(unreadable.errors()).extracting(RowError::field)
                .containsExactlyInAnyOrder("type", "ledgerDate", "amount");
        assertThat(unreadable.errors()).filteredOn(error -> error.field().equals("amount")).singleElement()
                .satisfies(error -> assertThat(error.reason()).matches("'1\\.5'(은|는) 금액으로 읽을 수 없습니다\\."));
    }

    @Test
    void boundaryValuesHaveNoError() {
        TemplateContent content = readAs(TemplateContent.class, "a.csv", lines(HEADER,
                "2000-01-01,지출,1,식비," + "가".repeat(200) + "," + "나".repeat(30),
                "2099-12-31,지출,10000000000,식비,,"));

        assertThat(content.rows()).hasSize(2).allSatisfy(row -> assertThat(row.errors()).isEmpty());
    }

    @Test
    void longMemoAndPaymentMethodAreErrorsAndKeptUpToThousandCharacters() {
        TemplateContent content = readAs(TemplateContent.class, "a.csv", lines(HEADER,
                "2026-12-01,지출,1000,식비," + "가".repeat(201) + "," + "나".repeat(31),
                "2026-12-01,지출,1000,식비," + "가".repeat(1500) + "," + "나".repeat(1500)));

        assertThat(content.rows()).hasSize(2);
        TemplateRow row = content.rows().get(0);
        assertThat(row.memo()).isEqualTo("가".repeat(201));
        assertThat(row.paymentMethod()).isEqualTo("나".repeat(31));
        assertThat(row.errors()).containsExactlyInAnyOrder(
                new RowError("memo", "메모는 200자 이하로 입력해주세요."),
                new RowError("paymentMethod", "결제수단은 30자 이하로 입력해주세요."));
        assertThat(content.rows().get(1).memo()).isEqualTo("가".repeat(1000));
        assertThat(content.rows().get(1).paymentMethod()).isEqualTo("나".repeat(1000));
    }

    @Test
    void readsSavedFormulaValueWithoutEvaluating() {
        // 저장된 값(3000)이 수식(1+1)의 계산 결과와 다르다. 계산하면 2가 된다
        String row = "<row r=\"2\">" + inlineCell("A2", "2026-12-01") + inlineCell("B2", "지출")
                + "<c r=\"C2\"><f>1+1</f><v>3000</v></c>" + inlineCell("D2", "식비") + "</row>";

        TemplateContent content = readAs(TemplateContent.class, "a.xlsx", xlsxOfSheetData(headerXmlRow() + row));

        assertThat(content.rows()).singleElement().satisfies(read -> {
            assertThat(read.amount()).isEqualTo(3000L);
            assertThat(read.errors()).isEmpty();
        });
    }

    @Test
    void formulaWithoutSavedValueIsErrorRow() {
        String row = "<row r=\"2\">" + inlineCell("A2", "2026-12-01") + inlineCell("B2", "지출")
                + "<c r=\"C2\"><f>1+1</f></c>" + inlineCell("D2", "식비") + "</row>";

        TemplateContent content = readAs(TemplateContent.class, "a.xlsx", xlsxOfSheetData(headerXmlRow() + row));

        assertThat(content.rows()).singleElement().satisfies(read -> {
            assertThat(read.amount()).isNull();
            assertThat(read.errors()).extracting(RowError::field).containsExactly("amount");
        });
    }

    // ---- 행 수 ----

    @Test
    void acceptsThousandRows() {
        assertThat(readAs(TemplateContent.class, "a.csv", templateCsv(1000)).rows()).hasSize(1000);
        assertThat(readAs(TemplateContent.class, "a.xlsx", xlsxOfRows(templateRows(1000))).rows()).hasSize(1000);
    }

    @Test
    void rejectsThousandAndOneRows() {
        rejected("a.csv", templateCsv(1001), "UPLOAD_ROW_LIMIT_EXCEEDED");
        rejected("a.xlsx", xlsxOfRows(templateRows(1001)), "UPLOAD_ROW_LIMIT_EXCEEDED");
    }

    @Test
    void emptyRowsAreNotCounted() {
        List<String[]> rows = new ArrayList<>();
        for (String[] row : templateRows(1000)) {
            rows.add(row);
            rows.add(new String[0]);
        }

        assertThat(readAs(TemplateContent.class, "a.xlsx", xlsxOfRows(rows)).rows()).hasSize(1000);
    }

    @Test
    void titleRowOfSpreadsheetIsCounted() {
        StringBuilder csv = new StringBuilder("12월 이용내역\n이용일,금액\n");
        csv.append("2026-12-01,1000\n".repeat(999));
        assertThat(readAs(SpreadsheetContent.class, "a.csv", utf8(csv.toString())).rows()).hasSize(1001);

        csv.append("2026-12-01,1000\n");
        rejected("a.csv", utf8(csv.toString()), "UPLOAD_ROW_LIMIT_EXCEEDED");
    }

    @Test
    void stopsCsvAtRowLimitWithoutReadingRest() {
        // 1,001번째 데이터 행 뒤에 닫히지 않은 따옴표가 있다. 끝까지 읽으면 UPLOAD_FILE_UNREADABLE이 된다
        byte[] file = concat(templateCsv(1005), utf8("2026-12-01,\"지출"));

        rejected("a.csv", file, "UPLOAD_ROW_LIMIT_EXCEEDED");
    }

    @Test
    void stopsXlsxAtRowLimitWithoutReadingRest() {
        StringBuilder data = new StringBuilder(headerXmlRow());
        for (int r = 2; r <= 1005; r++) {
            data.append("<row r=\"").append(r).append("\">").append(inlineCell("A" + r, "2026-12-01"))
                    .append("</row>");
        }
        // 뒤쪽 XML이 깨져 있다. 끝까지 읽으면 UPLOAD_FILE_UNREADABLE이 된다
        String xml = UploadFileFixtures.sheetXml(data + "<row r=\"1006\"><<<");

        rejected("a.xlsx", xlsxWithSheetXml(xml), "UPLOAD_ROW_LIMIT_EXCEEDED");
    }

    @Test
    void headerOnlyOrEmptySheetHasNoRows() {
        rejected("a.csv", lines(HEADER), "UPLOAD_NO_ROWS");
        rejected("a.csv", lines("이용일,금액"), "UPLOAD_NO_ROWS");
        rejected("a.csv", lines("", ",,,"), "UPLOAD_NO_ROWS");
        rejected("a.xlsx", xlsxOfRows(templateRows(0)), "UPLOAD_NO_ROWS");
        rejected("a.xlsx", xlsx(workbook -> workbook.createSheet("s")), "UPLOAD_NO_ROWS");
    }

    // ---- 글자 ----

    @Test
    void readsUtf8BomCsvAsTemplate() {
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

        TemplateContent content = readAs(TemplateContent.class, "a.csv", concat(bom, templateCsv(1)));

        assertThat(content.rows()).extracting(TemplateRow::type, TemplateRow::categoryName)
                .containsExactly(tuple(CategoryType.EXPENSE, "식비"));
    }

    @Test
    void readsCp949Csv() {
        byte[] file = (HEADER + "\r\n2026-12-01,지출,1000,식비,똠얌꿍,카드\r\n").getBytes(CP949);

        TemplateContent content = readAs(TemplateContent.class, "a.csv", file);

        assertThat(content.rows()).extracting(TemplateRow::memo).containsExactly("똠얌꿍");
    }

    @Test
    void rejectsCsvThatIsNeitherUtf8NorCp949() {
        rejected("a.csv", new byte[] {'a', (byte) 0xFF, (byte) 0xFF, '\n', 'b', '\n'}, "UPLOAD_FILE_UNREADABLE");
    }

    @Test
    void rejectsBrokenCsvQuote() {
        rejected("a.csv", lines(HEADER, "2026-12-01,\"지출,1000"), "UPLOAD_FILE_UNREADABLE");
    }
}
