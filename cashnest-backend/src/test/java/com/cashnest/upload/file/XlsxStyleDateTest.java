package com.cashnest.upload.file;

import static com.cashnest.upload.file.UploadFileFixtures.inlineCell;
import static com.cashnest.upload.file.UploadFileFixtures.readAs;
import static com.cashnest.upload.file.UploadFileFixtures.unzip;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfSheetData;
import static com.cashnest.upload.file.UploadFileFixtures.zip;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * 스타일 파일에서 날짜 셀을 가리는 판정. 판정 결과는 POI의 StylesTable로 읽던 때와 같아야 한다. 모두 가상 파일이다.
 */
class XlsxStyleDateTest {

    private static final String STYLES = "xl/styles.xml";
    // 2026-12-01의 엑셀 일련번호
    private static final String N = "46357";
    private static final String D = "2026-12-01";

    // ---- 판정과 무관한 부분 ----

    @Test
    @DisplayName("날짜 판정과 무관한 스타일(색 목록)이 잘못되어도 읽고 날짜를 알아본다")
    void ignoresBrokenPartsUnrelatedToDates() {
        String styles = cellXfs(xf(14))
                + "<colors><indexedColors><rgbColor rgb=\"ZZ\"/></indexedColors></colors>";

        assertThat(read(styles, "0")).containsExactly(D);
    }

    // ---- cellXfs와 numFmts만 쓴다 ----

    @Test
    @DisplayName("cellXfs의 내장 서식과 사용자 서식으로 날짜를 가린다. numFmtId가 없는 xf는 날짜가 아니다")
    void judgesByCellXfs() {
        String styles = numFmts(numFmt(164, "yyyy-mm-dd"), numFmt(165, "#,##0"))
                + cellXfs(xf(0), xf(14), xf(164), xf(165), "<xf/>");

        assertThat(read(styles, "0", "1", "2", "3", "4")).containsExactly(N, D, D, N, N);
    }

    @Test
    @DisplayName("s가 없는 셀은 cellXfs의 첫 번째 서식을 따른다")
    void cellWithoutStyleUsesTheFirstXf() {
        assertThat(read(cellXfs(xf(14), xf(0)), null, "1")).containsExactly(D, N);
    }

    @Test
    @DisplayName("cellStyleXfs의 xf는 세지도 쓰지도 않는다")
    void ignoresCellStyleXfs() {
        String dateStyleXfs = "<cellStyleXfs count=\"2\">" + xf(14) + xf(14) + "</cellStyleXfs>";
        assertThat(read(dateStyleXfs + cellXfs(xf(0), "<xf xfId=\"1\"/>"), "0", "1")).containsExactly(N, N);

        String plainStyleXfs = "<cellStyleXfs count=\"2\">" + xf(0) + xf(0) + "</cellStyleXfs>";
        assertThat(read(plainStyleXfs + cellXfs(xf(14)), "0", "1")).containsExactly(D, N);
    }

    @Test
    @DisplayName("applyNumberFormat이 0이어도 xf의 numFmtId를 쓴다")
    void ignoresApplyNumberFormat() {
        assertThat(read(cellXfs("<xf numFmtId=\"14\" applyNumberFormat=\"0\"/>"), "0")).containsExactly(D);
    }

    @Test
    @DisplayName("dxfs의 numFmt는 쓰지 않는다")
    void ignoresDxfNumberFormats() {
        String dxfs = "<dxfs count=\"2\"><dxf>" + numFmt(164, "yyyy-mm-dd") + "</dxf><dxf>"
                + numFmt(165, "yyyy-mm-dd") + "</dxf></dxfs>";
        assertThat(read(numFmts(numFmt(164, "0.00")) + cellXfs(xf(164), xf(165)) + dxfs, "0", "1"))
                .containsExactly(N, N);

        String plainDxfs = "<dxfs count=\"1\"><dxf>" + numFmt(164, "0.00") + "</dxf></dxfs>";
        assertThat(read(numFmts(numFmt(164, "yyyy-mm-dd")) + cellXfs(xf(164)) + plainDxfs, "0"))
                .containsExactly(D);
    }

    // ---- 없거나 벗어난 값 ----

    @Test
    @DisplayName("범위를 벗어난 스타일 번호는 날짜가 아니다")
    void styleIndexOutOfRangeIsNotADate() {
        assertThat(read(cellXfs(xf(14)), "1", "99", "-1")).containsExactly(N, N, N);
    }

    @Test
    @DisplayName("cellXfs가 비었거나 없으면 날짜가 아니다")
    void emptyCellXfsHasNoDates() {
        assertThat(read("<cellXfs count=\"0\"/>", null, "0")).containsExactly(N, N);
        assertThat(read(numFmts(numFmt(164, "yyyy-mm-dd")), null, "0")).containsExactly(N, N);
    }

    @Test
    @DisplayName("스타일 파일이 없으면 날짜가 아니다")
    void missingStylesPartHasNoDates() {
        Map<String, byte[]> entries = unzip(sheet(null, "0", "1"));
        assertThat(entries.remove(STYLES)).isNotNull();
        for (String name : List.of("[Content_Types].xml", "xl/_rels/workbook.xml.rels")) {
            String xml = new String(entries.get(name), StandardCharsets.UTF_8);
            String removed = xml.replaceAll("<(Override|Relationship)\\b[^>]*styles\\.xml[^>]*/>", "");
            assertThat(removed).isNotEqualTo(xml);
            entries.put(name, utf8(removed));
        }

        assertThat(dataCells(zip(entries))).containsExactly(N, N);
    }

    // ---- numFmts ----

    @Test
    @DisplayName("같은 id의 numFmt가 여러 번이면 마지막 것을 쓴다")
    void lastNumberFormatWins() {
        String styles = numFmts(numFmt(164, "yyyy-mm-dd"), numFmt(164, "0.00"), numFmt(165, "0.00"),
                numFmt(165, "yyyy-mm-dd")) + cellXfs(xf(164), xf(165));

        assertThat(read(styles, "0", "1")).containsExactly(N, D);
    }

    @Test
    @DisplayName("내장 id를 덮어쓴 서식: 날짜가 아닌 내장 id는 글자로 판정하고 날짜인 내장 id는 그대로 날짜다")
    void overriddenBuiltinFormats() {
        String styles = numFmts(numFmt(2, "yyyy-mm-dd"), numFmt(14, "0.00"), numFmt(30, "0.00"),
                numFmt(22, "#,##0")) + cellXfs(xf(2), xf(14), xf(30), xf(22));

        assertThat(read(styles, "0", "1", "2", "3")).containsExactly(D, D, D, D);
    }

    @Test
    @DisplayName("numFmts가 cellXfs 뒤에 있어도 같다")
    void numberFormatsAfterCellXfs() {
        String styles = cellXfs(xf(164), xf(165)) + numFmts(numFmt(164, "yyyy-mm-dd"), numFmt(165, "0.00"));

        assertThat(read(styles, "0", "1")).containsExactly(D, N);
    }

    @Test
    @DisplayName("사용자 서식의 글자로 날짜와 시각을 가린다")
    void judgesCustomFormatText() {
        String styles = numFmts(
                numFmt(164, "[$-412]yyyy&quot;년&quot; m&quot;월&quot; d&quot;일&quot;"),
                numFmt(165, "#,##0&quot;원&quot;"),
                numFmt(166, "h:mm"),
                numFmt(167, "0.00E+00"),
                numFmt(168, "[Red]0"))
                + cellXfs(xf(164), xf(165), xf(166), xf(167), xf(168));

        assertThat(read(styles, "0", "1", "2", "3", "4")).containsExactly(D, N, D, N, N);
    }

    // ---- 내장 서식 ----

    @Test
    @DisplayName("내장 날짜 서식(14~22, 45~47)과 한글 내장 날짜 서식(27~31, 34~36, 50~58)")
    void builtinDateFormats() {
        int[] ids = IntStream.rangeClosed(0, 60).toArray();
        String styles = cellXfs(IntStream.of(ids).mapToObj(XlsxStyleDateTest::xf).toArray(String[]::new));
        String[] indexes = IntStream.of(ids).mapToObj(Integer::toString).toArray(String[]::new);

        List<String> expected = IntStream.of(ids)
                .mapToObj(id -> between(id, 14, 22) || between(id, 27, 31) || between(id, 34, 36)
                        || between(id, 45, 47) || between(id, 50, 58) ? D : N)
                .toList();

        assertThat(read(styles, indexes)).containsExactlyElementsOf(expected);
    }

    // ---- 많은 항목 ----

    @Test
    @DisplayName("xf와 numFmt가 많아도 뒤쪽 서식까지 알아본다")
    void judgesAmongManyEntries() {
        int count = 20_000;
        String formats = IntStream.range(0, count)
                .mapToObj(i -> numFmt(164 + i, i == count - 1 ? "yyyy-mm-dd" : "0.00"))
                .collect(java.util.stream.Collectors.joining());
        String xfs = IntStream.range(0, count).mapToObj(i -> xf(164 + i))
                .collect(java.util.stream.Collectors.joining());
        String styles = "<numFmts>" + formats + "</numFmts><cellXfs>" + xfs + "</cellXfs>";

        assertThat(read(styles, Integer.toString(count - 1), Integer.toString(count - 2))).containsExactly(D, N);
    }

    // ---- 파일 만들기 ----

    private static boolean between(int value, int from, int to) {
        return value >= from && value <= to;
    }

    private static String xf(int numFmtId) {
        return "<xf numFmtId=\"" + numFmtId + "\"/>";
    }

    private static String numFmt(int id, String code) {
        return "<numFmt numFmtId=\"" + id + "\" formatCode=\"" + code + "\"/>";
    }

    private static String cellXfs(String... xfs) {
        return "<cellXfs count=\"" + xfs.length + "\">" + String.join("", xfs) + "</cellXfs>";
    }

    private static String numFmts(String... formats) {
        return "<numFmts count=\"" + formats.length + "\">" + String.join("", formats) + "</numFmts>";
    }

    /** 머리글 행과, 스타일 번호마다 같은 숫자 셀 하나를 둔 행. null은 s가 없는 셀이다. */
    private static byte[] sheet(String styles, String... styleIndexes) {
        StringBuilder data = new StringBuilder("<row r=\"1\">" + inlineCell("A1", "값") + "</row><row r=\"2\">");
        for (String index : styleIndexes) {
            data.append("<c").append(index == null ? "" : " s=\"" + index + "\"").append("><v>").append(N)
                    .append("</v></c>");
        }
        byte[] file = xlsxOfSheetData(data.append("</row>").toString());
        if (styles == null) {
            return file;
        }
        Map<String, byte[]> entries = unzip(file);
        assertThat(entries).containsKey(STYLES);
        entries.put(STYLES, utf8("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" + styles
                + "</styleSheet>"));
        return zip(entries);
    }

    private static List<String> read(String styles, String... styleIndexes) {
        // s가 없는 셀 하나만 넘기면 가변 인자가 null 배열이 된다
        return dataCells(sheet(styles, styleIndexes == null ? new String[] {null} : styleIndexes));
    }

    private static List<String> dataCells(byte[] file) {
        return readAs(SpreadsheetContent.class, "a.xlsx", file).rows().get(1).cells();
    }
}
