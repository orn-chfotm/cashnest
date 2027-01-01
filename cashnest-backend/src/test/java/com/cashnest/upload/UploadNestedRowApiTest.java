package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.headerXmlRow;
import static com.cashnest.upload.file.UploadFileFixtures.inlineCell;
import static com.cashnest.upload.file.UploadFileFixtures.xlsxOfSheetData;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** 접수 API는 {@code row}가 중첩된 xlsx를 거절하고 아무것도 남기지 않는다. 가상 데이터다. */
class UploadNestedRowApiTest extends UploadFlowTestSupport {

    @Test
    void xlsxWithNestedRowIsRejectedWithoutSideEffects() throws Exception {
        Member member = newMember();
        String sheetData = headerXmlRow()
                + "<row r=\"2\">" + inlineCell("A2", "2026-12-01")
                + "<row r=\"3\">" + inlineCell("A3", "2026-12-02") + "</row>"
                + "</row>";

        rejected(upload(member, "nested.xlsx", xlsxOfSheetData(sheetData)), 400, "UPLOAD_FILE_UNREADABLE");

        assertThat(uploadCount(member.id())).isZero();
        assertThat(used(member.id())).isZero();
    }
}
