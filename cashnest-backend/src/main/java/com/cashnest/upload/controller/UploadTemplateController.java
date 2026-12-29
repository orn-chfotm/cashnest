package com.cashnest.upload.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "업로드", description = "파일 업로드로 거래 등록")
@SecurityRequirement(name = "cookieAuth")
@RestController
@RequestMapping("/api/uploads")
public class UploadTemplateController {

    private static final MediaType XLSX =
            MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    // 미리 만든 파일을 그대로 보낸다
    private static final Resource TEMPLATE = new ClassPathResource("upload/cashnest-upload-template.xlsx");

    @Operation(summary = "템플릿 내려받기", description = "거래를 옮겨 적어 올릴 템플릿 엑셀 파일을 내려받는다.")
    @ApiResponses(@ApiResponse(responseCode = "200", description = "템플릿 xlsx 파일"))
    @GetMapping("/template")
    public ResponseEntity<Resource> download() {
        String disposition = ContentDisposition.attachment().filename(TEMPLATE.getFilename()).build().toString();
        return ResponseEntity.ok()
                .contentType(XLSX)
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition)
                .body(TEMPLATE);
    }
}
