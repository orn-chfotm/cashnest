import java.io.ByteArrayOutputStream;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * 리뷰용 측정 코드. 5MB와 압축률 100배 제한을 모두 통과하는 가상 xlsx를 메모리에서 만들어 읽는다. 파일을 쓰지 않는다.
 * 인자: 종류(entries, styles, blank, wide) 개수
 */
public class XlsxLimitProbe {

    static final String R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    static final String NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    static final String MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.";
    static final String XML = "<?xml version=\"1.0\"?>";
    static final String ROW = "<row><c t=\"inlineStr\"><is><t>a</t></is></c></row>";
    static final Random RANDOM = new Random(1);

    public static void main(String[] args) throws Exception {
        int count = Integer.parseInt(args[1]);
        byte[] file = switch (args[0]) {
            case "entries" -> book(ROW, 10, "", 0, count);
            case "styles" -> book(ROW, 10, "<font><b/><i/></font>", count, 0);
            case "blank" -> book("<row><c r=\"XFD1\" t=\"inlineStr\"><is><t> </t></is></c></row>", count, "", 0, 0);
            case "wide" -> book("<row><c r=\"XFD1\" t=\"inlineStr\"><is><t>a</t></is></c></row>", count, "", 0, 0);
            default -> throw new IllegalArgumentException(args[0]);
        };
        Method read = Class.forName("com.cashnest.upload.file.XlsxRowReader").getDeclaredMethod("read", byte[].class);
        read.setAccessible(true);
        System.gc();
        ManagementFactory.getMemoryPoolMXBeans().forEach(MemoryPoolMXBean::resetPeakUsage);
        long startedAt = System.nanoTime();
        String outcome;
        try {
            outcome = "OK rows=" + ((List<?>) read.invoke(null, (Object) file)).size();
        } catch (InvocationTargetException e) {
            outcome = e.getCause().getClass().getName();
        }
        long ms = (System.nanoTime() - startedAt) / 1_000_000;
        long peak = ManagementFactory.getMemoryPoolMXBeans().stream().filter(p -> p.getName().contains("Old Gen"))
                .mapToLong(p -> p.getPeakUsage().getUsed()).sum();
        System.out.println(args[0] + " " + count + " fileKB=" + file.length / 1024 + " result=" + outcome + " ms=" + ms
                + " peakOldGenMB=" + peak / 1048576);
    }

    static byte[] book(String row, int rows, String font, int fonts, int extra) throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            put(zip, "[Content_Types].xml", XML
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                    + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"" + MIME + "sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"" + MIME + "worksheet+xml\"/>"
                    + "<Override PartName=\"/xl/styles.xml\" ContentType=\"" + MIME + "styles+xml\"/></Types>", "", 0, "");
            put(zip, "_rels/.rels", rels("officeDocument", "xl/workbook.xml", ""), "", 0, "");
            put(zip, "xl/workbook.xml", XML + "<workbook xmlns=\"" + NS + "\" xmlns:r=\"" + R
                    + "\"><sheets><sheet name=\"a\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>", "", 0, "");
            put(zip, "xl/_rels/workbook.xml.rels", rels("worksheet", "worksheets/sheet1.xml",
                    "<Relationship Id=\"rId2\" Type=\"" + R + "/styles\" Target=\"styles.xml\"/>"), "", 0, "");
            put(zip, "xl/styles.xml", XML + "<styleSheet xmlns=\"" + NS + "\"><fonts>", font, fonts,
                    "</fonts></styleSheet>");
            put(zip, "xl/worksheets/sheet1.xml", XML + "<worksheet xmlns=\"" + NS + "\"><sheetData>", row, rows,
                    "</sheetData></worksheet>");
            for (int i = 0; i < extra; i++) {
                // 48MB짜리 항목. 시트와 연결되지 않아도 POI가 모두 풀어 메모리에 둔다
                put(zip, "xl/media/x" + i + ".xml", "<x>", "a".repeat(1000), 48 * 1024, "</x>");
            }
        }
        return bytes.toByteArray();
    }

    static String rels(String type, String target, String more) {
        return XML + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"" + R + "/" + type + "\" Target=\"" + target + "\"/>" + more
                + "</Relationships>";
    }

    // 1,000글자쯤마다 짧은 임의의 주석을 넣어 압축률을 100배 아래로 낮춘다
    static void put(ZipOutputStream zip, String name, String head, String part, int times, String tail)
            throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(head.getBytes(StandardCharsets.UTF_8));
        byte[] repeated = part.getBytes(StandardCharsets.UTF_8);
        int sinceNoise = 0;
        for (int i = 0; i < times; i++) {
            zip.write(repeated);
            sinceNoise += repeated.length;
            if (sinceNoise >= 1000) {
                StringBuilder noise = new StringBuilder("<!--");
                for (int k = 0; k < 12; k++) {
                    noise.append((char) ('a' + RANDOM.nextInt(26)));
                }
                zip.write(noise.append("-->").toString().getBytes(StandardCharsets.UTF_8));
                sinceNoise = 0;
            }
        }
        zip.write(tail.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }
}
