package com.cashnest.upload.file;

import static com.cashnest.upload.file.UploadFileFixtures.HEADER;
import static com.cashnest.upload.file.UploadFileFixtures.SHEET_LIMIT;
import static com.cashnest.upload.file.UploadFileFixtures.concat;
import static com.cashnest.upload.file.UploadFileFixtures.encode;
import static com.cashnest.upload.file.UploadFileFixtures.lines;
import static com.cashnest.upload.file.UploadFileFixtures.quadrants;
import static com.cashnest.upload.file.UploadFileFixtures.templateRows;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfRows;
import static com.cashnest.upload.file.XlsxReadGateFixtures.occupy;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.cashnest.global.error.exception.ApplicationException;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** 파일 읽기와 xlsx 읽기 자리. 자리가 찬 동안 기다린 쪽은 짧은 대기 뒤 거절된다. */
@ExtendWith(OutputCaptureExtension.class)
class UploadFileReaderXlsxGateTest {

    private final XlsxReadGate gate = new XlsxReadGate(1, Duration.ofMillis(100));
    private final UploadFileReader reader = new UploadFileReader(gate);

    @Test
    void xlsxIsRejectedWhileTheSlotIsTakenWithoutUnreadableWarning(CapturedOutput output) throws Exception {
        try (var held = occupy(gate)) {
            assertRejected("a.xlsx", xlsxOfRows(templateRows(1)), "UPLOAD_QUEUE_FULL");
            // 읽지 않았으므로 깨진 파일인지도 알 수 없다
            assertRejected("a.xlsx", concat(utf8("PK"), utf8("broken")), "UPLOAD_QUEUE_FULL");
        }

        assertThat(output.getAll()).doesNotContain("upload file unreadable");
    }

    @Test
    void otherKindsDoNotWaitForTheSlot() throws Exception {
        try (var held = occupy(gate)) {
            assertThat(reader.read("a.csv", lines(HEADER, "2026-12-01,지출,1000,식비,점심,카드")))
                    .isInstanceOf(TemplateContent.class);
            assertThat(reader.read("a.txt", utf8("가상 1000원"))).isInstanceOf(TextContent.class);
            assertThat(reader.read("a.jpg", encode(quadrants(40, 40), "jpg"))).isInstanceOf(ReceiptContent.class);
            assertThat(reader.read("a.png", encode(quadrants(40, 40), "png"))).isInstanceOf(ReceiptContent.class);
        }
    }

    @Test
    void xlsxRejectedBySizeOrFormatDoesNotWaitForTheSlot() throws Exception {
        try (var held = occupy(gate)) {
            assertRejected("a.xlsx", new byte[SHEET_LIMIT + 1], "FILE_TOO_LARGE");
            assertRejected("a.xlsx", utf8("not a zip"), "UPLOAD_FILE_TYPE_UNSUPPORTED");
            assertRejected("a.xlsx", new byte[0], "UPLOAD_NO_ROWS");
        }
    }

    @Test
    void nextXlsxIsReadAfterABrokenOne() {
        assertRejected("a.xlsx", concat(utf8("PK"), utf8("broken")), "UPLOAD_FILE_UNREADABLE");

        assertThat(reader.read("a.xlsx", xlsxOfRows(templateRows(1)))).isInstanceOf(TemplateContent.class);
    }

    private void assertRejected(String fileName, byte[] content, String code) {
        assertThat(catchThrowable(() -> reader.read(fileName, content))).as(fileName)
                .isInstanceOfSatisfying(ApplicationException.class,
                        e -> assertThat(e.getExceptionCode().getCode()).isEqualTo(code));
    }
}
