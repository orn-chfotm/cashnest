package com.cashnest.upload.file;

import static com.cashnest.upload.file.UploadFileFixtures.CP949;
import static com.cashnest.upload.file.UploadFileFixtures.concat;
import static com.cashnest.upload.file.UploadFileFixtures.lines;
import static com.cashnest.upload.file.UploadFileFixtures.readAs;
import static com.cashnest.upload.file.UploadFileFixtures.rejected;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.upload.domain.UploadSourceType;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class UploadFileReaderTextTest {

    @Test
    void keepsLineNumbersAndSkipsBlankLines() {
        TextContent content = readAs(TextContent.class, "a.TXT", lines("점심 12000원", "", "   ", "택시 8000원"));

        assertThat(content.sourceType()).isEqualTo(UploadSourceType.TEXT);
        assertThat(content.lines()).containsExactly(new TextLine(1, "점심 12000원"), new TextLine(4, "택시 8000원"));
    }

    @Test
    void removesBom() {
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

        TextContent content = readAs(TextContent.class, "a.txt", concat(bom, utf8("점심 12000원")));

        assertThat(content.lines()).containsExactly(new TextLine(1, "점심 12000원"));
    }

    @Test
    void readsCp949() {
        TextContent content = readAs(TextContent.class, "a.txt", "똠얌꿍 9000원\r\n".getBytes(CP949));

        assertThat(content.lines()).containsExactly(new TextLine(1, "똠얌꿍 9000원"));
    }

    @Test
    void rejectsUndecodableText() {
        rejected("a.txt", new byte[] {'a', (byte) 0xFF, (byte) 0xFF}, "UPLOAD_FILE_UNREADABLE");
    }

    @Test
    void acceptsFortyLinesExcludingBlankLines() {
        List<String> source = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            source.add("점심 1000원");
            source.add("");
        }

        assertThat(readAs(TextContent.class, "a.txt", lines(source.toArray(String[]::new))).lines()).hasSize(40);
    }

    @Test
    void rejectsFortyOneLines() {
        rejected("a.txt", lines("점심 1000원\n".repeat(41).split("\n")), "UPLOAD_TEXT_LIMIT_EXCEEDED");
    }

    @Test
    void acceptsFourThousandCharacters() {
        assertThat(readAs(TextContent.class, "a.txt", utf8("가".repeat(4000))).lines()).hasSize(1);
    }

    @Test
    void rejectsFourThousandAndOneCharacters() {
        rejected("a.txt", utf8("가".repeat(4001)), "UPLOAD_TEXT_LIMIT_EXCEEDED");
    }

    @Test
    void largeTextIsTextLimitNotFileSize() {
        rejected("a.txt", utf8("a".repeat(6 * 1024 * 1024)), "UPLOAD_TEXT_LIMIT_EXCEEDED");
    }

    @Test
    void blankOnlyTextHasNoRows() {
        rejected("a.txt", lines("", "   ", "\t"), "UPLOAD_NO_ROWS");
    }
}
