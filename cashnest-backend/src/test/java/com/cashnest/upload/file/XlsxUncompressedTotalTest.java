package com.cashnest.upload.file;

import static com.cashnest.upload.file.UploadFileFixtures.SHEET_LIMIT;
import static com.cashnest.upload.file.UploadFileFixtures.readAs;
import static com.cashnest.upload.file.UploadFileFixtures.rejected;
import static com.cashnest.upload.file.UploadFileFixtures.templateRows;
import static com.cashnest.upload.file.UploadFileFixtures.unzip;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfRows;
import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.ToIntBiFunction;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * 엑셀에서 압축을 푼 크기는 모든 항목의 합계가 50MB까지다. 덧붙임 항목은 항목별 상한(50MB)과 압축률 검사를
 * 통과하도록 1KB마다 임의의 40바이트를 섞는다.
 */
@Timeout(20)
class XlsxUncompressedTotalTest {

    private static final int MB = 1024 * 1024;
    private static final int TOTAL_LIMIT = 50 * MB;
    private static final String CODE = "UPLOAD_FILE_UNREADABLE";

    /** ZIP에 적는 압축 전 크기를 정한다. 첫 값은 항목 이름, 둘째 값은 실제 크기다. */
    private static final ToIntBiFunction<String, Integer> HONEST = (name, size) -> size;
    private static final ToIntBiFunction<String, Integer> UNDERSTATED =
            (name, size) -> name.startsWith("xl/padding") ? 1000 : size;

    @Test
    @DisplayName("압축을 푼 합계가 정확히 50MB면 읽는다")
    void totalOfExactlyFiftyMegabytesIsRead() {
        byte[] file = xlsxOfTotal(TOTAL_LIMIT, HONEST);

        assertThat(readAs(TemplateContent.class, "a.xlsx", file).rows()).hasSize(1);
    }

    @Test
    @DisplayName("압축을 푼 합계가 50MB를 1바이트 넘으면 거절한다")
    void totalOneByteOverFiftyMegabytesIsRejected() {
        rejected("a.xlsx", xlsxOfTotal(TOTAL_LIMIT + 1, HONEST), CODE);
    }

    @Test
    @DisplayName("항목이 각각 20MB여도 셋의 합계가 50MB를 넘으면 거절한다")
    void threeTwentyMegabyteEntriesAreRejected() {
        rejected("a.xlsx", xlsxWithPadding(HONEST, 20 * MB, 20 * MB, 20 * MB), CODE);
    }

    @Test
    @DisplayName("ZIP에 크기를 작게 적어도 합계 안쪽이면 읽는다(아래 거절의 대조)")
    void understatedSizesWithinTheTotalAreRead() {
        byte[] file = xlsxWithPadding(UNDERSTATED, 16 * MB, 16 * MB);

        assertThat(readAs(TemplateContent.class, "a.xlsx", file).rows()).hasSize(1);
    }

    @Test
    @DisplayName("ZIP에 크기를 작게 적어도 실제로 푼 합계가 50MB를 넘으면 거절한다")
    void understatedSizesDoNotHideTheTotal() {
        rejected("a.xlsx", xlsxWithPadding(UNDERSTATED, 20 * MB, 20 * MB, 20 * MB), CODE);
    }

    @Test
    @DisplayName("크기를 local header에 적은 ZIP도 압축을 푼 합계가 정확히 50MB면 읽는다")
    void totalOfExactlyFiftyMegabytesWithSizesInLocalHeadersIsRead() {
        byte[] file = xlsxOfTotalWithSizesInLocalHeaders(TOTAL_LIMIT);

        assertThat(readAs(TemplateContent.class, "a.xlsx", file).rows()).hasSize(1);
    }

    @Test
    @DisplayName("크기를 local header에 적은 ZIP도 압축을 푼 합계가 50MB를 1바이트 넘으면 거절한다")
    void totalOneByteOverFiftyMegabytesWithSizesInLocalHeadersIsRejected() {
        rejected("a.xlsx", xlsxOfTotalWithSizesInLocalHeaders(TOTAL_LIMIT + 1), CODE);
    }

    // ---- 파일 ----

    private static Map<String, byte[]> template() {
        Map<String, byte[]> entries = unzip(xlsxOfRows(templateRows(1)));
        String types = new String(entries.get("[Content_Types].xml"), StandardCharsets.UTF_8);
        entries.put("[Content_Types].xml", utf8(types.replace("</Types>",
                "<Default Extension=\"bin\" ContentType=\"application/octet-stream\"/></Types>")));
        return entries;
    }

    /** 모든 항목의 압축을 푼 크기 합이 정확히 {@code total}바이트인 템플릿. */
    private static byte[] xlsxOfTotal(int total, ToIntBiFunction<String, Integer> declared) {
        return xlsxWithPadding(declared, paddingSizes(total));
    }

    /** {@link #xlsxOfTotal}과 내용은 같고 정확한 CRC와 크기를 local header에 적은 ZIP. */
    private static byte[] xlsxOfTotalWithSizesInLocalHeaders(int total) {
        return checkedSize(zip(padded(paddingSizes(total)), HONEST, true));
    }

    private static int[] paddingSizes(int total) {
        int rest = total - template().values().stream().mapToInt(data -> data.length).sum();
        return new int[] {rest / 3, rest / 3, rest - 2 * (rest / 3)};
    }

    private static byte[] xlsxWithPadding(ToIntBiFunction<String, Integer> declared, int... sizes) {
        return checkedSize(zip(padded(sizes), declared, false));
    }

    private static byte[] checkedSize(byte[] file) {
        assertThat(file.length).isLessThan(SHEET_LIMIT);
        return file;
    }

    private static Map<String, byte[]> padded(int... sizes) {
        Map<String, byte[]> entries = template();
        Random random = new Random(1);
        byte[] noise = new byte[40];
        for (int i = 0; i < sizes.length; i++) {
            byte[] data = new byte[sizes[i]];
            for (int from = 0; from + noise.length <= data.length; from += 1024) {
                random.nextBytes(noise);
                System.arraycopy(noise, 0, data, from, noise.length);
            }
            entries.put("xl/padding" + i + ".bin", data);
        }
        return entries;
    }

    /**
     * 크기를 마음대로 적을 수 있도록 ZIP을 직접 쓴다. 압축 전 크기는 {@code declared}가 정한 값을 중앙 목록에 적고,
     * {@code sizesInHeader}가 거짓이면 데이터 뒤의 설명(data descriptor)에, 참이면 머리(local header)에 CRC, 압축 크기와 함께
     * 적는다. 머리에 작게 적으면 POI가 항목 크기 불일치로 거절해 합계를 확인할 수 없으므로 작게 적는 경우는 설명을 쓴다.
     */
    private static byte[] zip(Map<String, byte[]> entries, ToIntBiFunction<String, Integer> declared,
                              boolean sizesInHeader) {
        // 일반 목적 비트 3: 크기를 data descriptor에 적는다
        short flags = (short) (sizesInHeader ? 0 : 8);
        ByteArrayOutputStream files = new ByteArrayOutputStream();
        ByteArrayOutputStream directory = new ByteArrayOutputStream();
        new LinkedHashMap<>(entries).forEach((name, data) -> {
            byte[] fileName = utf8(name);
            byte[] compressed = deflate(data);
            CRC32 crc = new CRC32();
            crc.update(data);
            int size = declared.applyAsInt(name, data.length);
            int offset = files.size();

            ByteBuffer local = little(30);
            local.putInt(0x04034b50).putShort((short) 20).putShort(flags).putShort((short) 8)
                    .putInt(0x00210000)
                    .putInt(sizesInHeader ? (int) crc.getValue() : 0)
                    .putInt(sizesInHeader ? compressed.length : 0)
                    .putInt(sizesInHeader ? size : 0)
                    .putShort((short) fileName.length).putShort((short) 0);
            files.writeBytes(local.array());
            files.writeBytes(fileName);
            files.writeBytes(compressed);
            if (!sizesInHeader) {
                ByteBuffer descriptor = little(16);
                descriptor.putInt(0x08074b50).putInt((int) crc.getValue()).putInt(compressed.length).putInt(size);
                files.writeBytes(descriptor.array());
            }

            ByteBuffer central = little(46);
            central.putInt(0x02014b50).putShort((short) 20).putShort((short) 20).putShort(flags)
                    .putShort((short) 8).putInt(0x00210000).putInt((int) crc.getValue()).putInt(compressed.length)
                    .putInt(size).putShort((short) fileName.length).putShort((short) 0).putShort((short) 0)
                    .putShort((short) 0).putShort((short) 0).putInt(0).putInt(offset);
            directory.writeBytes(central.array());
            directory.writeBytes(fileName);
        });
        ByteBuffer end = little(22);
        end.putInt(0x06054b50).putShort((short) 0).putShort((short) 0).putShort((short) entries.size())
                .putShort((short) entries.size()).putInt(directory.size()).putInt(files.size()).putShort((short) 0);
        files.writeBytes(directory.toByteArray());
        files.writeBytes(end.array());
        return files.toByteArray();
    }

    private static ByteBuffer little(int size) {
        return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static byte[] deflate(byte[] data) {
        Deflater deflater = new Deflater(Deflater.DEFAULT_COMPRESSION, true);
        try {
            deflater.setInput(data);
            deflater.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[64 * 1024];
            while (!deflater.finished()) {
                out.write(buffer, 0, deflater.deflate(buffer));
            }
            return out.toByteArray();
        } finally {
            deflater.end();
        }
    }
}
