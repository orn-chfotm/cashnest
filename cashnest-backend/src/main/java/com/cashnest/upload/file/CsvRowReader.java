package com.cashnest.upload.file;

import com.cashnest.global.error.exception.ApplicationException;
import com.cashnest.upload.code.UploadExceptionCode;
import java.io.IOException;
import java.util.List;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;

/** CSV를 한 행씩 읽는다. */
final class CsvRowReader {

    // 빈 줄을 버리면 행 번호가 파일과 어긋난다
    private static final CSVFormat FORMAT = CSVFormat.DEFAULT.builder().setIgnoreEmptyLines(false).get();

    private CsvRowReader() {
    }

    static List<SheetRow> read(String text) throws IOException {
        SheetRows rows = new SheetRows();
        try (CSVParser parser = CSVParser.parse(text, FORMAT)) {
            int rowNumber = 0;
            for (CSVRecord record : parser) {
                rows.add(++rowNumber, limitColumns(record.toList()), false);
            }
        }
        return rows.toList();
    }

    // 열 수 제한 뒤쪽이 모두 공백이면 잘라 낸다
    private static List<String> limitColumns(List<String> cells) {
        if (cells.size() <= SheetRows.MAX_COLUMNS) {
            return cells;
        }
        if (!cells.subList(SheetRows.MAX_COLUMNS, cells.size()).stream().allMatch(String::isBlank)) {
            throw new ApplicationException(UploadExceptionCode.UPLOAD_COLUMN_LIMIT_EXCEEDED);
        }
        return cells.subList(0, SheetRows.MAX_COLUMNS);
    }
}
