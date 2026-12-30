package com.cashnest.upload.file;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.cashnest.global.error.exception.ApplicationException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/** 업로드 테스트 파일을 메모리에서 만든다. 모두 가상 데이터다. */
public final class UploadFileFixtures {

    public static final String HEADER = "날짜,유형,금액,카테고리,메모,결제수단";
    public static final Charset CP949 = Charset.forName("x-windows-949");
    public static final int PHOTO_LIMIT = 10_485_760;
    public static final int SHEET_LIMIT = 5_242_880;

    private static final String SHEET1 = "xl/worksheets/sheet1.xml";

    private UploadFileFixtures() {
    }

    // ---- 결과 확인 ----

    public static <T extends UploadContent> T readAs(Class<T> type, String fileName, byte[] content) {
        UploadContent result = reader().read(fileName, content);
        assertThat(result).isInstanceOf(type);
        return type.cast(result);
    }

    public static ApplicationException rejected(String fileName, byte[] content, String code) {
        Throwable thrown = catchThrowable(() -> reader().read(fileName, content));
        assertThat(thrown).isInstanceOf(ApplicationException.class);
        ApplicationException exception = (ApplicationException) thrown;
        assertThat(exception.getExceptionCode().getCode()).isEqualTo(code);
        return exception;
    }

    // 다른 읽기와 자리를 나누지 않는 읽기
    private static UploadFileReader reader() {
        return new UploadFileReader(new XlsxReadGate(1, XlsxReadGateFixtures.LIMIT));
    }

    // ---- 텍스트, CSV ----

    public static byte[] utf8(String text) {
        return text.getBytes(StandardCharsets.UTF_8);
    }

    public static byte[] lines(String... lines) {
        return utf8(String.join("\r\n", lines) + "\r\n");
    }

    /** 머리글 1줄과 데이터 {@code rows}줄. */
    public static byte[] templateCsv(int rows) {
        StringBuilder builder = new StringBuilder(HEADER).append("\n");
        for (int i = 0; i < rows; i++) {
            builder.append("2026-12-01,지출,1000,식비,점심,카드\n");
        }
        return utf8(builder.toString());
    }

    // ---- 엑셀 ----

    public static byte[] xlsx(Consumer<Workbook> content) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            content.accept(workbook);
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 문자열 셀만 있는 첫 시트. null인 셀은 만들지 않고, 빈 배열은 행을 만들지 않는다. */
    public static byte[] xlsxOfRows(List<String[]> rows) {
        return xlsx(workbook -> fill(workbook.createSheet("s"), rows));
    }

    public static void fill(Sheet sheet, List<String[]> rows) {
        for (int r = 0; r < rows.size(); r++) {
            String[] values = rows.get(r);
            if (values.length == 0) {
                continue;
            }
            var row = sheet.createRow(r);
            for (int c = 0; c < values.length; c++) {
                if (values[c] != null) {
                    row.createCell(c).setCellValue(values[c]);
                }
            }
        }
    }

    public static List<String[]> templateRows(int dataRows) {
        List<String[]> rows = new ArrayList<>();
        rows.add(HEADER.split(","));
        for (int i = 0; i < dataRows; i++) {
            rows.add(new String[] {"2026-12-01", "지출", "1000", "식비", "점심", "카드"});
        }
        return rows;
    }

    /** 첫 시트의 {@code <sheetData>} 안쪽 XML을 직접 적은 xlsx. */
    public static byte[] xlsxOfSheetData(String sheetData) {
        return xlsxWithSheetXml(sheetXml(sheetData));
    }

    public static byte[] xlsxWithSheetXml(String sheetXml) {
        Map<String, byte[]> entries = unzip(xlsx(workbook -> workbook.createSheet("s")));
        assertThat(entries).containsKey(SHEET1);
        entries.put(SHEET1, utf8(sheetXml));
        return zip(entries);
    }

    /** 첫 시트의 XML이 공백 {@code megabytes}MB인 xlsx. 테스트 힙을 아끼려고 조각으로 압축한다. */
    public static byte[] zipBombXlsx(int megabytes) {
        Map<String, byte[]> entries = unzip(xlsx(workbook -> workbook.createSheet("s")));
        entries.remove(SHEET1);
        byte[] chunk = new byte[1024 * 1024];
        Arrays.fill(chunk, (byte) ' ');
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            try (ZipOutputStream out = new ZipOutputStream(bytes)) {
                for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                    write(out, new ZipEntry(entry.getKey()), entry.getValue());
                }
                out.putNextEntry(new ZipEntry(SHEET1));
                out.write(utf8("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"));
                for (int i = 0; i < megabytes; i++) {
                    out.write(chunk);
                }
                out.write(utf8("<sheetData/></worksheet>"));
                out.closeEntry();
            }
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static String sheetXml(String sheetData) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">"
                + "<sheetData>" + sheetData + "</sheetData></worksheet>";
    }

    public static String inlineCell(String reference, String value) {
        return "<c r=\"" + reference + "\" t=\"inlineStr\"><is><t>" + value + "</t></is></c>";
    }

    public static String headerXmlRow() {
        String[] names = HEADER.split(",");
        StringBuilder builder = new StringBuilder("<row r=\"1\">");
        for (int i = 0; i < names.length; i++) {
            builder.append(inlineCell((char) ('A' + i) + "1", names[i]));
        }
        return builder.append("</row>").toString();
    }

    /** 압축을 풀지 않는 덧붙임 항목을 넣어 정확히 {@code size}바이트로 만든다. */
    public static byte[] padXlsx(byte[] xlsx, int size) {
        Map<String, byte[]> entries = unzip(xlsx);
        String types = new String(entries.get("[Content_Types].xml"), StandardCharsets.UTF_8);
        entries.put("[Content_Types].xml", utf8(types.replace("</Types>",
                "<Default Extension=\"bin\" ContentType=\"application/octet-stream\"/></Types>")));
        int base = zipWithPadding(entries, 0).length;
        byte[] padded = zipWithPadding(entries, size - base);
        assertThat(padded).hasSize(size);
        return padded;
    }

    private static byte[] zipWithPadding(Map<String, byte[]> entries, int length) {
        byte[] padding = new byte[length];
        new Random(1).nextBytes(padding);
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            try (ZipOutputStream out = new ZipOutputStream(bytes)) {
                for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                    write(out, new ZipEntry(entry.getKey()), entry.getValue());
                }
                ZipEntry stored = new ZipEntry("xl/padding.bin");
                CRC32 crc = new CRC32();
                crc.update(padding);
                stored.setMethod(ZipEntry.STORED);
                stored.setSize(padding.length);
                stored.setCompressedSize(padding.length);
                stored.setCrc(crc.getValue());
                write(out, stored, padding);
            }
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static Map<String, byte[]> unzip(byte[] zip) {
        Map<String, byte[]> entries = new LinkedHashMap<>();
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
                entries.put(entry.getName(), in.readAllBytes());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return entries;
    }

    public static byte[] zip(Map<String, byte[]> entries) {
        try (ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            try (ZipOutputStream out = new ZipOutputStream(bytes)) {
                for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                    write(out, new ZipEntry(entry.getKey()), entry.getValue());
                }
            }
            return bytes.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void write(ZipOutputStream out, ZipEntry entry, byte[] data) throws IOException {
        out.putNextEntry(entry);
        out.write(data);
        out.closeEntry();
    }

    // ---- 사진 ----

    /** 사분면이 빨강(왼쪽 위), 초록(오른쪽 위), 파랑(왼쪽 아래), 노랑(오른쪽 아래)인 그림. */
    public static BufferedImage quadrants(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        Color[] colors = {Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW};
        for (int i = 0; i < 4; i++) {
            graphics.setColor(colors[i]);
            graphics.fillRect((i % 2) * width / 2, (i / 2) * height / 2, width / 2, height / 2);
        }
        graphics.dispose();
        return image;
    }

    public static byte[] encode(BufferedImage image, String format) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            assertThat(ImageIO.write(image, format, out)).isTrue();
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public static BufferedImage decode(byte[] image) {
        try {
            return ImageIO.read(new ByteArrayInputStream(image));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** 끝(EOI, IEND) 뒤에 0을 붙여 정확히 {@code size}바이트로 만든다. 그림은 그대로 읽힌다. */
    public static byte[] padImage(byte[] image, int size) {
        return Arrays.copyOf(image, size);
    }

    /** 화소 데이터 없이 머리(IHDR)만 있는 png. */
    public static byte[] pngHeader(int width, int height) {
        byte[] ihdr = concat(utf8("IHDR"), int4(width), int4(height), new byte[] {8, 2, 0, 0, 0});
        CRC32 crc = new CRC32();
        crc.update(ihdr);
        byte[] signature = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
        byte[] end = concat(int4(0), utf8("IEND"), new byte[] {(byte) 0xAE, 0x42, 0x60, (byte) 0x82});
        return concat(signature, int4(13), ihdr, int4((int) crc.getValue()), end);
    }

    /**
     * JPEG의 {@code offset} 위치에 EXIF(APP1)를 넣는다. 회전값과 GPS 정보(지도 기준 문자열)를 담는다.
     */
    public static byte[] withExif(byte[] jpeg, int offset, int orientation, boolean littleEndian, String gpsText) {
        byte[] gps = utf8(gpsText + "\0");
        Tiff tiff = new Tiff(littleEndian);
        tiff.raw(utf8(littleEndian ? "II" : "MM"));
        tiff.u2(42);
        tiff.u4(8);
        // IFD0: 항목 2개. 8 + 2 + 2*12 + 4 = 38에서 GPS IFD가 시작한다
        tiff.u2(2);
        tiff.u2(0x0112);
        tiff.u2(3);
        tiff.u4(1);
        tiff.u2(orientation);
        tiff.u2(0);
        tiff.u2(0x8825);
        tiff.u2(4);
        tiff.u4(1);
        tiff.u4(38);
        tiff.u4(0);
        // GPS IFD: 항목 1개. 문자열은 38 + 2 + 12 + 4 = 56에 둔다
        tiff.u2(1);
        tiff.u2(0x0012);
        tiff.u2(2);
        tiff.u4(gps.length);
        tiff.u4(56);
        tiff.u4(0);
        tiff.raw(gps);
        byte[] body = concat(utf8("Exif"), new byte[] {0, 0}, tiff.bytes());
        int length = body.length + 2;
        byte[] segment = concat(new byte[] {(byte) 0xFF, (byte) 0xE1, (byte) (length >> 8), (byte) length}, body);
        return concat(Arrays.copyOfRange(jpeg, 0, offset), segment, Arrays.copyOfRange(jpeg, offset, jpeg.length));
    }

    public static byte[] concat(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) {
            out.writeBytes(part);
        }
        return out.toByteArray();
    }

    private static byte[] int4(int value) {
        return new byte[] {(byte) (value >>> 24), (byte) (value >>> 16), (byte) (value >>> 8), (byte) value};
    }

    private static final class Tiff {

        private final ByteArrayOutputStream out = new ByteArrayOutputStream();
        private final boolean littleEndian;

        private Tiff(boolean littleEndian) {
            this.littleEndian = littleEndian;
        }

        private void raw(byte[] bytes) {
            out.writeBytes(bytes);
        }

        private void u2(int value) {
            out.write(littleEndian ? value & 0xFF : (value >> 8) & 0xFF);
            out.write(littleEndian ? (value >> 8) & 0xFF : value & 0xFF);
        }

        private void u4(int value) {
            if (littleEndian) {
                u2(value & 0xFFFF);
                u2(value >>> 16);
            } else {
                u2(value >>> 16);
                u2(value & 0xFFFF);
            }
        }

        private byte[] bytes() {
            return out.toByteArray();
        }
    }
}
