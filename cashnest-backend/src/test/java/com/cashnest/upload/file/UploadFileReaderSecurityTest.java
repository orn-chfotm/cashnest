package com.cashnest.upload.file;

import static com.cashnest.upload.file.UploadFileFixtures.HEADER;
import static com.cashnest.upload.file.UploadFileFixtures.PHOTO_LIMIT;
import static com.cashnest.upload.file.UploadFileFixtures.SHEET_LIMIT;
import static com.cashnest.upload.file.UploadFileFixtures.concat;
import static com.cashnest.upload.file.UploadFileFixtures.encode;
import static com.cashnest.upload.file.UploadFileFixtures.lines;
import static com.cashnest.upload.file.UploadFileFixtures.padImage;
import static com.cashnest.upload.file.UploadFileFixtures.padXlsx;
import static com.cashnest.upload.file.UploadFileFixtures.quadrants;
import static com.cashnest.upload.file.UploadFileFixtures.readAs;
import static com.cashnest.upload.file.UploadFileFixtures.rejected;
import static com.cashnest.upload.file.UploadFileFixtures.sheetXml;
import static com.cashnest.upload.file.UploadFileFixtures.templateRows;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfRows;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxWithSheetXml;
import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.global.error.exception.ApplicationException;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.poi.hssf.usermodel.HSSFWorkbook;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.poifs.crypt.EncryptionInfo;
import org.apache.poi.poifs.crypt.EncryptionMode;
import org.apache.poi.poifs.crypt.Encryptor;
import org.apache.poi.poifs.filesystem.POIFSFileSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class UploadFileReaderSecurityTest {

    // ---- 종류 ----

    @ParameterizedTest
    @ValueSource(strings = {"a.heic", "a.HEIF", "a.xls", "a.pdf", "a.webp", "a.zip", "a", "a.xlsx.exe", ""})
    void rejectsUnsupportedExtension(String fileName) {
        rejected(fileName, lines(HEADER), "UPLOAD_FILE_TYPE_UNSUPPORTED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.xlsx", "a.jpg", "a.jpeg", "a.png"})
    void rejectsTextRenamedToBinaryExtension(String fileName) {
        rejected(fileName, lines(HEADER, "2026-12-01,지출,1000,식비,,"), "UPLOAD_FILE_TYPE_UNSUPPORTED");
    }

    @Test
    void rejectsHeicRenamedToJpg() {
        byte[] heic = concat(new byte[] {0, 0, 0, 24}, utf8("ftypheic"), new byte[64]);

        rejected("a.jpg", heic, "UPLOAD_FILE_TYPE_UNSUPPORTED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.csv", "a.txt"})
    void rejectsNulInTextFile(String fileName) {
        rejected(fileName, new byte[] {'a', ',', 'b', '\n', 'c', 0, 'd', '\n'}, "UPLOAD_FILE_TYPE_UNSUPPORTED");
    }

    @Test
    void rejectsBinaryRenamedToCsv() {
        rejected("a.csv", xlsxOfRows(templateRows(1)), "UPLOAD_FILE_TYPE_UNSUPPORTED");
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.xlsx", "a.csv", "a.txt", "a.jpg", "a.png"})
    void emptyFileHasNoRows(String fileName) {
        rejected(fileName, new byte[0], "UPLOAD_NO_ROWS");
    }

    // ---- 암호, 옛 형식, 깨진 파일 ----

    @Test
    void rejectsPasswordProtectedXlsx() throws Exception {
        byte[] plain = xlsxOfRows(templateRows(1));
        try (POIFSFileSystem fileSystem = new POIFSFileSystem();
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Encryptor encryptor = new EncryptionInfo(EncryptionMode.agile).getEncryptor();
            encryptor.confirmPassword("test-password");
            try (OutputStream encrypted = encryptor.getDataStream(fileSystem)) {
                new ByteArrayInputStream(plain).transferTo(encrypted);
            }
            fileSystem.writeFilesystem(out);

            rejected("a.xlsx", out.toByteArray(), "UPLOAD_FILE_UNREADABLE");
        }
    }

    @Test
    void rejectsOldXlsRenamedToXlsx() throws IOException {
        try (HSSFWorkbook workbook = new HSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            workbook.createSheet("s").createRow(0).createCell(0).setCellValue("날짜");
            workbook.write(out);

            rejected("a.xlsx", out.toByteArray(), "UPLOAD_FILE_UNREADABLE");
        }
    }

    @Test
    void rejectsBrokenXlsx() {
        byte[] broken = concat(new byte[] {'P', 'K', 3, 4}, utf8("not a zip"));

        rejected("a.xlsx", broken, "UPLOAD_FILE_UNREADABLE");
    }

    // ---- 압축 폭탄, 외부 참조 ----

    @Test
    void rejectsZipBomb() {
        // 압축을 풀면 120MB, 파일은 200KB 안팎이다
        byte[] file = UploadFileFixtures.zipBombXlsx(120);
        assertThat(file.length).isLessThan(SHEET_LIMIT);

        rejected("a.xlsx", file, "UPLOAD_FILE_UNREADABLE");
    }

    @Test
    void limitsUncompressedEntrySizeToFiftyMegabytes() {
        readAs(TemplateContent.class, "a.xlsx", xlsxOfRows(templateRows(1)));

        assertThat(ZipSecureFile.getMaxEntrySize()).isEqualTo(50L * 1024 * 1024);
    }

    @Test
    void rejectsExternalEntity(@TempDir Path directory) throws IOException {
        Path secret = Files.writeString(directory.resolve("secret.txt"), "TOP-SECRET-VALUE");
        String xml = sheetXml("<row r=\"1\"><c r=\"A1\" t=\"inlineStr\"><is><t>&xxe;</t></is></c></row>"
                + "<row r=\"2\"><c r=\"A2\" t=\"inlineStr\"><is><t>x</t></is></c></row>")
                .replace("<worksheet", "<!DOCTYPE worksheet [<!ENTITY xxe SYSTEM \"" + secret.toUri()
                        + "\">]><worksheet");

        ApplicationException exception = rejected("a.xlsx", xlsxWithSheetXml(xml), "UPLOAD_FILE_UNREADABLE");

        assertThat(exception.getMessage()).doesNotContain("TOP-SECRET-VALUE");
    }

    // ---- 예외와 로그 ----

    @ParameterizedTest
    @ValueSource(strings = {"xlsx", "csv", "jpg"})
    void unreadableExceptionHasNoCauseAndLogsOnlyExceptionClass(String extension, CapturedOutput output) {
        byte[] content = switch (extension) {
            case "xlsx" -> concat(new byte[] {'P', 'K', 3, 4}, utf8("PRIVATE-CONTENT"));
            case "csv" -> utf8("a,b\n\"PRIVATE-CONTENT");
            default -> concat(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}, utf8("PRIVATE-CONTENT"));
        };

        ApplicationException exception = rejected("private-name." + extension, content, "UPLOAD_FILE_UNREADABLE");

        assertThat(exception.getCause()).isNull();
        assertThat(exception.getSuppressed()).isEmpty();
        assertThat(exception.getMessage())
                .isEqualTo("파일을 읽을 수 없습니다. 파일이 깨졌거나 암호가 걸려 있지 않은지 확인해주세요.");
        assertThat(new String(output.getAll().getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8))
                .containsPattern("\\w+Exception")
                .doesNotContain("private-name")
                .doesNotContain("PRIVATE-CONTENT");
    }

    // ---- 크기 ----

    @Test
    void acceptsPhotoOfExactlyTenMegabytes() {
        byte[] photo = padImage(encode(quadrants(320, 160), "jpg"), PHOTO_LIMIT);

        readAs(ReceiptContent.class, "a.jpg", photo);
    }

    @ParameterizedTest
    @ValueSource(strings = {"a.jpg", "a.jpeg", "a.png"})
    void rejectsPhotoOverTenMegabytes(String fileName) {
        ApplicationException exception = rejected(fileName,
                padImage(encode(quadrants(320, 160), "jpg"), PHOTO_LIMIT + 1), "FILE_TOO_LARGE");

        assertThat(exception.getExceptionCode().getHttpStatus().value()).isEqualTo(413);
        assertThat(exception.getMessage())
                .isEqualTo("파일이 너무 큽니다. 사진은 10MB, 엑셀·CSV는 5MB까지 올릴 수 있습니다.");
    }

    @Test
    void acceptsXlsxOfExactlyFiveMegabytes() {
        byte[] file = padXlsx(xlsxOfRows(templateRows(1)), SHEET_LIMIT);

        assertThat(readAs(TemplateContent.class, "a.xlsx", file).rows()).hasSize(1);
    }

    @Test
    void rejectsXlsxOverFiveMegabytes() {
        rejected("a.xlsx", padXlsx(xlsxOfRows(templateRows(1)), SHEET_LIMIT + 1), "FILE_TOO_LARGE");
    }

    @Test
    void acceptsCsvOfExactlyFiveMegabytesAndRejectsOneByteMore() {
        String head = HEADER + "\n2026-12-01,지출,1000,식비,";
        String memo = "a".repeat(SHEET_LIMIT - utf8(head).length);

        assertThat(readAs(TemplateContent.class, "a.csv", utf8(head + memo)).rows()).hasSize(1);
        rejected("a.csv", utf8(head + memo + "a"), "FILE_TOO_LARGE");
    }

    @Test
    void sizeIsCheckedBeforeContent() {
        rejected("a.xlsx", new byte[SHEET_LIMIT + 1], "FILE_TOO_LARGE");
        rejected("a.png", new byte[PHOTO_LIMIT + 1], "FILE_TOO_LARGE");
    }
}
