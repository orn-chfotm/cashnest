package com.cashnest.upload.file;

import static com.cashnest.upload.file.UploadFileFixtures.decode;
import static com.cashnest.upload.file.UploadFileFixtures.encode;
import static com.cashnest.upload.file.UploadFileFixtures.fill;
import static com.cashnest.upload.file.UploadFileFixtures.pngHeader;
import static com.cashnest.upload.file.UploadFileFixtures.quadrants;
import static com.cashnest.upload.file.UploadFileFixtures.readAs;
import static com.cashnest.upload.file.UploadFileFixtures.rejected;
import static com.cashnest.upload.file.UploadFileFixtures.templateRows;
import static com.cashnest.upload.file.UploadFileFixtures.withExif;
import static com.cashnest.upload.file.UploadFileFixtures.xlsx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.cashnest.upload.domain.UploadSourceType;
import java.awt.Color;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import org.apache.poi.util.DefaultTempFileCreationStrategy;
import org.apache.poi.util.TempFile;
import org.apache.poi.util.TempFileCreationStrategy;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class UploadFileReaderImageTest {

    // ---- 회전값(EXIF) ----

    // 저장한 그림은 왼쪽 위부터 R, G, B, Y다. 기대값은 바로 세운 그림의 왼쪽 위, 오른쪽 위, 왼쪽 아래, 오른쪽 아래 색이다
    @ParameterizedTest
    @CsvSource({
        "1, RGBY, false, false",
        "2, GRYB, false, false",
        "3, YBGR, false, false",
        "4, BYRG, false, false",
        "5, RBGY, true, false",
        "6, BRYG, true, false",
        "7, YGBR, true, false",
        "8, GYRB, true, false",
        "6, BRYG, true, true",
    })
    void appliesExifOrientation(int orientation, String expected, boolean swapsSides, boolean littleEndian) {
        byte[] photo = withExif(encode(quadrants(320, 160), "jpg"), 2, orientation, littleEndian, "GPS-MARK");

        BufferedImage result = decodeReceipt("a.jpg", photo);

        assertThat(result.getWidth()).isEqualTo(swapsSides ? 160 : 320);
        assertThat(result.getHeight()).isEqualTo(swapsSides ? 320 : 160);
        assertThat(corners(result)).isEqualTo(expected);
    }

    @Test
    void appliesExifPlacedAfterJfifSegment() {
        byte[] jpeg = encode(quadrants(320, 160), "jpg");
        // SOI(2) 뒤의 JFIF(APP0) 길이를 건너뛴 위치
        int afterJfif = 4 + (((jpeg[4] & 0xFF) << 8) | (jpeg[5] & 0xFF));

        BufferedImage result = decodeReceipt("a.jpg", withExif(jpeg, afterJfif, 3, false, "GPS-MARK"));

        assertThat(corners(result)).isEqualTo("YBGR");
    }

    @Test
    void removesExifAndLocation() {
        byte[] photo = withExif(encode(quadrants(320, 160), "jpg"), 2, 1, false, "SECRET-LOCATION");

        ReceiptContent content = readAs(ReceiptContent.class, "a.JPG", photo);

        assertThat(content.sourceType()).isEqualTo(UploadSourceType.RECEIPT);
        assertThat(content.jpeg()).startsWith((byte) 0xFF, (byte) 0xD8, (byte) 0xFF);
        assertThat(new String(content.jpeg(), StandardCharsets.ISO_8859_1))
                .doesNotContain("Exif")
                .doesNotContain("SECRET-LOCATION");
    }

    // ---- 크기 줄이기 ----

    @ParameterizedTest
    @CsvSource({"3000, 2000", "1000, 6000"})
    void shrinksToAboutOnePointOneMegapixelsKeepingRatio(int width, int height) {
        BufferedImage result = decodeReceipt("a.jpg", encode(quadrants(width, height), "jpg"));

        assertThat((long) result.getWidth() * result.getHeight()).isBetween(1_000_000L, 1_200_000L);
        assertThat((double) result.getWidth() / result.getHeight())
                .isCloseTo((double) width / height, org.assertj.core.data.Percentage.withPercentage(1));
        assertThat(corners(result)).isEqualTo("RGBY");
    }

    @Test
    void doesNotEnlargeSmallPhoto() {
        BufferedImage result = decodeReceipt("a.png", encode(quadrants(320, 160), "png"));

        assertThat(result.getWidth()).isEqualTo(320);
        assertThat(result.getHeight()).isEqualTo(160);
        assertThat(corners(result)).isEqualTo("RGBY");
    }

    @Test
    void transparentPngBackgroundBecomesWhite() {
        BufferedImage transparent = new BufferedImage(200, 100, BufferedImage.TYPE_INT_ARGB);

        BufferedImage result = decodeReceipt("a.png", encode(transparent, "png"));

        Color center = new Color(result.getRGB(100, 50));
        assertThat(center.getRed()).isGreaterThan(245);
        assertThat(center.getGreen()).isGreaterThan(245);
        assertThat(center.getBlue()).isGreaterThan(245);
    }

    // ---- 화소 수 ----

    @ParameterizedTest
    @CsvSource({"10001, 10000", "100000001, 1", "50000, 50000"})
    void rejectsMoreThanHundredMegapixels(int width, int height) {
        rejected("a.png", pngHeader(width, height), "UPLOAD_IMAGE_RESOLUTION_EXCEEDED");
    }

    @Test
    void exactlyHundredMegapixelsPassesResolutionCheck() {
        // 화소 데이터가 없는 파일이라 화소 검사를 지난 뒤 읽기에서 실패한다
        rejected("a.png", pngHeader(10000, 10000), "UPLOAD_FILE_UNREADABLE");
    }

    // ---- 못 읽는 사진 ----

    @Test
    void rejectsCmykJpeg() throws IOException {
        Raster raster = Raster.createInterleavedRaster(java.awt.image.DataBuffer.TYPE_BYTE, 16, 16, 4, new Point());
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ImageOutputStream out = ImageIO.createImageOutputStream(bytes)) {
            writer.setOutput(out);
            writer.write(new IIOImage(raster, null, null));
        } finally {
            writer.dispose();
        }
        byte[] cmyk = bytes.toByteArray();
        assertThatThrownBy(() -> ImageIO.read(new java.io.ByteArrayInputStream(cmyk)))
                .isInstanceOf(IOException.class);

        rejected("a.jpg", cmyk, "UPLOAD_FILE_UNREADABLE");
    }

    @Test
    void rejectsBrokenJpeg() {
        rejected("a.jpg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 1, 2, 3}, "UPLOAD_FILE_UNREADABLE");
    }

    // ---- 임시 파일 ----

    @Test
    void readsPhotoWithoutImageIoDiskCache(@TempDir Path directory) throws IOException {
        byte[] photo = encode(quadrants(3000, 2000), "jpg");
        boolean useCache = ImageIO.getUseCache();
        Path cache = Files.createDirectory(directory.resolve("cache"));
        try {
            ImageIO.setUseCache(true);
            ImageIO.setCacheDirectory(cache.toFile());
            // 캐시 폴더를 없애면 디스크 캐시를 쓰는 스트림은 만들 수 없다
            Files.delete(cache);

            readAs(ReceiptContent.class, "a.jpg", photo);
        } finally {
            ImageIO.setCacheDirectory(null);
            ImageIO.setUseCache(useCache);
        }
    }

    @Test
    void readsXlsxWithoutPoiTempFile() {
        byte[] file = xlsx(workbook -> fill(workbook.createSheet("s"), templateRows(1000)));
        List<String> created = new ArrayList<>();
        TempFile.setTempFileCreationStrategy(new TempFileCreationStrategy() {
            @Override
            public java.io.File createTempFile(String prefix, String suffix) throws IOException {
                created.add(prefix);
                throw new IOException("임시 파일 금지");
            }

            @Override
            public java.io.File createTempDirectory(String prefix) throws IOException {
                created.add(prefix);
                throw new IOException("임시 폴더 금지");
            }
        });
        try {
            assertThat(readAs(TemplateContent.class, "a.xlsx", file).rows()).hasSize(1000);
            assertThat(created).isEmpty();
        } finally {
            TempFile.setTempFileCreationStrategy(new DefaultTempFileCreationStrategy());
        }
    }

    private static BufferedImage decodeReceipt(String fileName, byte[] photo) {
        return decode(readAs(ReceiptContent.class, fileName, photo).jpeg());
    }

    // 각 사분면 가운데의 색을 R, G, B, Y 글자로 적는다
    private static String corners(BufferedImage image) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            int x = image.getWidth() * (i % 2 == 0 ? 1 : 3) / 4;
            int y = image.getHeight() * (i / 2 == 0 ? 1 : 3) / 4;
            Color color = new Color(image.getRGB(x, y));
            boolean red = color.getRed() > 180;
            boolean green = color.getGreen() > 180;
            boolean blue = color.getBlue() > 180;
            result.append(red && green && !blue ? 'Y'
                    : red && !green && !blue ? 'R'
                    : !red && green && !blue ? 'G'
                    : !red && !green && blue ? 'B' : '?');
        }
        return result.toString();
    }
}
