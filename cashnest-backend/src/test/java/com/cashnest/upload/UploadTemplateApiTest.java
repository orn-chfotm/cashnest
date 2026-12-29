package com.cashnest.upload;

import static com.cashnest.upload.file.UploadFileFixtures.HEADER;
import static com.cashnest.upload.file.UploadFileFixtures.readAs;
import static com.cashnest.upload.file.UploadFileFixtures.rejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cashnest.category.domain.CategoryType;
import com.cashnest.support.ApiTestSupport;
import com.cashnest.upload.file.TemplateContent;
import com.cashnest.upload.file.TemplateRow;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MvcResult;

class UploadTemplateApiTest extends ApiTestSupport {

    private static final String PATH = "/api/uploads/template";
    private static final String XLSX_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @Test
    void requiresLogin() throws Exception {
        mockMvc.perform(get(PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(content().json(UNAUTHORIZED_BODY));
    }

    @Test
    void downloadsXlsxAsAttachmentWithoutWrapping() throws Exception {
        MvcResult result = download();

        assertThat(result.getResponse().getContentType()).isEqualTo(XLSX_TYPE);
        assertThat(result.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION))
                .startsWith("attachment")
                .contains(".xlsx");
        assertThat(result.getResponse().getContentAsByteArray()).startsWith((byte) 'P', (byte) 'K');
    }

    @Test
    void firstRowIsTemplateHeaderAndUntouchedTemplateHasNoRows() throws Exception {
        byte[] template = download().getResponse().getContentAsByteArray();

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(template))) {
            List<String> header = new ArrayList<>();
            for (Cell cell : workbook.getSheetAt(0).getRow(0)) {
                header.add(cell.getStringCellValue());
            }
            assertThat(header).containsExactly(HEADER.split(","));
        }
        rejected("template.xlsx", template, "UPLOAD_NO_ROWS");
    }

    @Test
    void filledTemplateIsReadAsTemplate() throws Exception {
        byte[] template = download().getResponse().getContentAsByteArray();
        byte[] filled;
        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(template));
                ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Row row = workbook.getSheetAt(0).createRow(1);
            String[] values = {"2026-12-01", "지출", "12000", "식비", "점심", "카드"};
            for (int i = 0; i < values.length; i++) {
                row.createCell(i).setCellValue(values[i]);
            }
            workbook.write(out);
            filled = out.toByteArray();
        }

        assertThat(readAs(TemplateContent.class, "template.xlsx", filled).rows()).containsExactly(new TemplateRow(2,
                CategoryType.EXPENSE, LocalDate.of(2026, 12, 1), 12000L, "식비", "점심", "카드", List.of()));
    }

    private MvcResult download() throws Exception {
        return mockMvc.perform(get(PATH).cookie(cookieOf(signupAndLogin(uniqueEmail()), "access_token")))
                .andExpect(status().isOk())
                .andReturn();
    }
}
