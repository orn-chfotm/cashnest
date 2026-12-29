package com.cashnest.upload.file;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CellValueParserTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "2026-12-01|2026-12-01",
        "2026.12.01|2026-12-01",
        "2026/12/01|2026-12-01",
        "20261201|2026-12-01",
        "2026-12-01 13:05:22|2026-12-01",
        "2026.12.01 09:00|2026-12-01",
        "2026/12/01 23:59:59|2026-12-01",
        "2026-12-01T09:00:00|2026-12-01",
        "20261201 1305|2026-12-01",
        "1999-12-31|1999-12-31",
        "2100-01-01|2100-01-01",
    })
    void parsesDate(String value, LocalDate expected) {
        assertThat(CellValueParser.parseDate(value)).contains(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "12-01", "12/01", "12.01", "12월 1일", "12월 삼일", "2026-02-30", "2026-13-01",
        "20261301", "abc", "2026-12-01abc"})
    void rejectsDate(String value) {
        assertThat(CellValueParser.parseDate(value)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "12000|12000",
        "12,000|12000",
        "1,234,567|1234567",
        "12,000원|12000",
        "12000 원|12000",
        "₩12,000|12000",
        "12,000₩|12000",
        "-5,000|-5000",
        "0|0",
        "10000000001|10000000001",
    })
    void parsesAmountKeepingSign(String value, long expected) {
        assertThat(CellValueParser.parseAmount(value)).contains(expected);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "원", "12000.5", "1.5", "12000.0", "abc", "1,2,3", "만이천원",
        "9223372036854775808", "1E10"})
    void rejectsAmount(String value) {
        assertThat(CellValueParser.parseAmount(value)).isEmpty();
    }
}
