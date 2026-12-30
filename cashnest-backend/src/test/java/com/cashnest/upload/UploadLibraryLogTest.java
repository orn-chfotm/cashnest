package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.inlineCell;
import static com.cashnest.upload.file.UploadFileFixtures.unzip;
import static com.cashnest.upload.file.UploadFileFixtures.utf8;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxWithSheetXml;
import static com.cashnest.upload.file.UploadFileFixtures.zip;
import static org.assertj.core.api.Assertions.assertThat;

import com.cashnest.upload.code.UploadExceptionCode;
import com.cashnest.upload.file.SpreadsheetContent;
import com.cashnest.upload.file.UploadFileReader;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/** 라이브러리가 직접 쓰는 로그에도 파일 내용이 없어야 한다. 로그 설정은 앱의 application.yml 그대로다. */
@ExtendWith(OutputCaptureExtension.class)
class UploadLibraryLogTest extends UploadTestSupport {

    private static final String SECRET = "PRIVATE 7c1e";
    private static final String MARKER = "capture-marker-5d0a";

    @Autowired
    private UploadFileReader reader;

    @Test
    @DisplayName("정상으로 읽히는 엑셀의 잘못된 링크 주소가 로그에 없다")
    void linkAddressOfAReadableFileIsNotLogged(CapturedOutput output) {
        byte[] file = xlsxWithBrokenLink(rows() + "</sheetData>");

        assertThat(reader.read("a.xlsx", file)).isInstanceOf(SpreadsheetContent.class);

        assertNotLogged(output);
    }

    @Test
    @DisplayName("읽지 못하는 엑셀의 잘못된 링크 주소가 로그에 없다")
    void linkAddressOfAnUnreadableFileIsNotLogged(CapturedOutput output) {
        byte[] file = xlsxWithBrokenLink(rows() + "<row r=\"3\"><<<");

        assertRejected(() -> reader.read("a.xlsx", file), UploadExceptionCode.UPLOAD_FILE_UNREADABLE);

        assertNotLogged(output);
    }

    // 출력을 잡고 있는지도 함께 확인한다
    private void assertNotLogged(CapturedOutput output) {
        LoggerFactory.getLogger(UploadLibraryLogTest.class).warn(MARKER);
        assertThat(output.getAll()).contains(MARKER).doesNotContain(SECRET);
    }

    private static String rows() {
        return "<sheetData><row r=\"1\">" + inlineCell("A1", "가") + "</row><row r=\"2\">" + inlineCell("A2", "나")
                + "</row>";
    }

    /** 첫 시트에 형식이 잘못된 mailto 링크가 있는 xlsx. */
    private static byte[] xlsxWithBrokenLink(String sheetData) {
        String relationships = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";
        boolean closed = sheetData.endsWith("</sheetData>");
        String sheet = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\""
                + relationships + "\">" + sheetData
                + (closed ? "<hyperlinks><hyperlink ref=\"A1\" r:id=\"rId1\"/></hyperlinks></worksheet>" : "");
        Map<String, byte[]> entries = unzip(xlsxWithSheetXml(sheet));
        entries.put("xl/worksheets/_rels/sheet1.xml.rels", utf8("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"" + relationships + "/hyperlink\" Target=\"mailto:" + SECRET
                + "@@[x\" TargetMode=\"External\"/></Relationships>"));
        return zip(entries);
    }
}
