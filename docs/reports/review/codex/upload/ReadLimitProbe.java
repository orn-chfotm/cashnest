import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Random;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** 리뷰용 측정 코드. 가상 데이터를 메모리에서 만들어 파일 읽기 클래스를 부른다. 파일을 쓰지 않는다. */
public class ReadLimitProbe {

    static final String R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
    static final String NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main";
    static final String MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.";
    static final String TYPES = "<?xml version=\"1.0\"?><Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
            + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
            + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
            + "<Override PartName=\"/xl/workbook.xml\" ContentType=\"" + MIME + "sheet.main+xml\"/>"
            + "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"" + MIME + "worksheet+xml\"/>"
            + "<Override PartName=\"/xl/styles.xml\" ContentType=\"" + MIME + "styles+xml\"/></Types>";
    static final String RELS_HEAD = "<?xml version=\"1.0\"?><Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">";
    static final String STYLES = "<?xml version=\"1.0\"?><styleSheet xmlns=\"" + NS + "\"></styleSheet>";
    static final String ROW = "<row><c t=\"inlineStr\"><is><t>a</t></is></c></row>";

    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "baseline" -> xlsx(book(ROW, 10, STYLES, "", 0, "", 0));
            case "entries" -> xlsx(book(ROW, 10, STYLES, "", 0, "", Integer.parseInt(args[1])));
            case "styles" -> xlsx(book(ROW, 10, "<?xml version=\"1.0\"?><styleSheet xmlns=\"" + NS + "\"><fonts>",
                    "<font><b/><i/></font>", Integer.parseInt(args[1]), "</fonts></styleSheet>", 0));
            case "wide" -> xlsx(book("<row><c r=\"XFD1\" t=\"inlineStr\"><is><t>a</t></is></c></row>",
                    Integer.parseInt(args[1]), STYLES, "", 0, "", 0));
            case "blank" -> xlsx(book("<row><c r=\"XFD1\" t=\"inlineStr\"><is><t> </t></is></c></row>",
                    Integer.parseInt(args[1]), STYLES, "", 0, "", 0));
            case "png" -> photo(png(Integer.parseInt(args[1]), Integer.parseInt(args[2]), Integer.parseInt(args[3]),
                    Integer.parseInt(args[4])));
            default -> throw new IllegalArgumentException(args[0]);
        }
    }

    static void xlsx(byte[] file) throws Exception {
        run("com.cashnest.upload.file.XlsxRowReader", "read", file);
    }

    static void photo(byte[] file) throws Exception {
        run("com.cashnest.upload.file.ReceiptImageReader", "shrink", file);
    }

    static void run(String type, String name, byte[] file) throws Exception {
        Method method = Class.forName(type).getDeclaredMethod(name, byte[].class);
        method.setAccessible(true);
        System.gc();
        ManagementFactory.getMemoryPoolMXBeans().forEach(MemoryPoolMXBean::resetPeakUsage);
        long startedAt = System.nanoTime();
        Object result = null;
        String outcome;
        try {
            result = method.invoke(null, (Object) file);
            outcome = result instanceof List<?> rows ? "OK rows=" + rows.size() : "OK bytes=" + ((byte[]) result).length;
        } catch (InvocationTargetException e) {
            outcome = e.getCause().getClass().getName();
        }
        long ms = (System.nanoTime() - startedAt) / 1_000_000;
        long peak = ManagementFactory.getMemoryPoolMXBeans().stream().filter(p -> p.getType() == MemoryType.HEAP)
                .mapToLong(p -> p.getPeakUsage().getUsed()).sum();
        System.gc();
        long used = Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
        System.out.println("fileBytes=" + file.length + " result=" + outcome + " ms=" + ms + " peakHeapMB="
                + peak / 1048576 + " afterGcMB=" + used / 1048576 + " holdsResult=" + (result != null));
    }

    static byte[] book(String row, int rows, String styles, String part, int parts, String tail, int extra)
            throws Exception {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            put(zip, "[Content_Types].xml", TYPES, "", 0, "");
            put(zip, "_rels/.rels", RELS_HEAD + "<Relationship Id=\"rId1\" Type=\"" + R
                    + "/officeDocument\" Target=\"xl/workbook.xml\"/></Relationships>", "", 0, "");
            put(zip, "xl/workbook.xml", "<?xml version=\"1.0\"?><workbook xmlns=\"" + NS + "\" xmlns:r=\"" + R
                    + "\"><sheets><sheet name=\"a\" sheetId=\"1\" r:id=\"rId1\"/></sheets></workbook>", "", 0, "");
            put(zip, "xl/_rels/workbook.xml.rels", RELS_HEAD + "<Relationship Id=\"rId1\" Type=\"" + R
                    + "/worksheet\" Target=\"worksheets/sheet1.xml\"/><Relationship Id=\"rId2\" Type=\"" + R
                    + "/styles\" Target=\"styles.xml\"/></Relationships>", "", 0, "");
            put(zip, "xl/styles.xml", styles, part, parts, tail);
            put(zip, "xl/worksheets/sheet1.xml", "<?xml version=\"1.0\"?><worksheet xmlns=\"" + NS + "\"><sheetData>",
                    row, rows, "</sheetData></worksheet>");
            // 압축률이 POI의 100배 제한에 걸리지 않게 1KB마다 조금씩 다른 글자를 넣는다
            Random random = new Random(1);
            for (int i = 0; i < extra; i++) {
                zip.putNextEntry(new ZipEntry("xl/media/x" + i + ".xml"));
                byte[] block = new byte[1024];
                for (int n = 0; n < 48 * 1024; n++) {
                    for (int k = 0; k < 6; k++) {
                        block[k * 150] = (byte) ('a' + random.nextInt(26));
                    }
                    zip.write(block);
                }
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    static void put(ZipOutputStream zip, String name, String head, String part, int times, String tail)
            throws Exception {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(head.getBytes(StandardCharsets.UTF_8));
        byte[] repeated = part.getBytes(StandardCharsets.UTF_8);
        for (int i = 0; i < times; i++) {
            zip.write(repeated);
        }
        zip.write(tail.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    static byte[] png(int width, int height, int depth, int color) throws Exception {
        int channels = color == 6 ? 4 : color == 2 ? 3 : 1;
        long rowBytes = ((long) width * channels * depth + 7) / 8 + 1;
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        try (DeflaterOutputStream deflater = new DeflaterOutputStream(data, new Deflater(9))) {
            byte[] zeros = new byte[65536];
            for (long left = rowBytes * height; left > 0; left -= zeros.length) {
                deflater.write(zeros, 0, (int) Math.min(left, zeros.length));
            }
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeLong(0x89504E470D0A1A0AL);
        chunk(out, "IHDR", ByteBuffer.allocate(13).putInt(width).putInt(height).put((byte) depth).put((byte) color)
                .put((byte) 0).put((byte) 0).put((byte) 0).array());
        chunk(out, "IDAT", data.toByteArray());
        chunk(out, "IEND", new byte[0]);
        return bytes.toByteArray();
    }

    static void chunk(DataOutputStream out, String type, byte[] body) throws Exception {
        byte[] name = type.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(body);
        out.writeInt(body.length);
        out.write(name);
        out.write(body);
        out.writeInt((int) crc.getValue());
    }
}
