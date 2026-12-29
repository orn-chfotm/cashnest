package com.cashnest.upload.controller;

import com.cashnest.global.response.FailResponse;
import com.cashnest.global.response.SuccessResponse;
import com.cashnest.upload.dto.UploadDetailResponse;
import com.cashnest.upload.dto.UploadResponse;
import com.cashnest.upload.dto.UploadSaveRequest;
import com.cashnest.upload.dto.UploadSaveResponse;
import com.cashnest.upload.service.UploadSaveService;
import com.cashnest.upload.service.UploadService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "업로드", description = "업로드 목록·후보 조회·취소·저장·버리기")
@SecurityRequirement(name = "cookieAuth")
@RestController
@RequestMapping("/api/uploads")
@RequiredArgsConstructor
public class UploadController {

    private final UploadService uploadService;
    private final UploadSaveService uploadSaveService;

    @Operation(summary = "업로드 목록", description = "로그인한 사용자의 업로드와 상태를 최근에 올린 순서로 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공. 업로드가 없으면 빈 목록이다.")
    })
    @GetMapping
    public SuccessResponse<List<UploadResponse>> list(@AuthenticationPrincipal Long userId) {
        return SuccessResponse.of(uploadService.list(userId));
    }

    @Operation(summary = "업로드 후보 조회", description = "확인을 기다리는 업로드의 등록 후보를 조회한다.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "조회 성공"),
            @ApiResponse(responseCode = "404",
                    description = "`UPLOAD_NOT_FOUND`: 업로드가 없거나, 다른 사용자의 것이거나, 보관 기간이 지났다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "409", description = "`UPLOAD_NOT_READY`: 확인 대기 상태가 아니다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @GetMapping("/{id}")
    public SuccessResponse<UploadDetailResponse> get(
            @AuthenticationPrincipal Long userId, @Parameter(description = "업로드 id") @PathVariable Long id) {
        return SuccessResponse.of(uploadService.get(userId, id));
    }

    @Operation(summary = "업로드 취소", description = "순서 대기나 처리 중인 업로드를 취소하고 예약한 AI 사용 1회를 돌려준다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "취소 성공"),
            @ApiResponse(responseCode = "404",
                    description = "`UPLOAD_NOT_FOUND`: 업로드가 없거나, 다른 사용자의 것이거나, 보관 기간이 지났다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "409", description = "`UPLOAD_ALREADY_FINISHED`: 이미 처리가 끝났다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @PostMapping("/{id}/cancel")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancel(
            @AuthenticationPrincipal Long userId, @Parameter(description = "업로드 id") @PathVariable Long id) {
        uploadService.cancel(userId, id);
    }

    @Operation(summary = "업로드 저장",
            description = "확인한 거래를 한 번에 저장하고 업로드를 지운다. 하나라도 저장할 수 없으면 아무것도 저장하지 않는다.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "저장 성공"),
            @ApiResponse(responseCode = "400",
                    description = "`INVALID_INPUT`, `BAD_REQUEST`, `LEDGER_CATEGORY_TYPE_MISMATCH`",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "404",
                    description = "`UPLOAD_NOT_FOUND`: 업로드가 없거나, 다른 사용자의 것이거나, 보관 기간이 지났다. "
                            + "`CATEGORY_NOT_FOUND`: 카테고리가 없거나 다른 사용자의 것이다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "409", description = "`UPLOAD_NOT_READY`: 확인 대기 상태가 아니다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @PostMapping("/{id}/ledgers")
    @ResponseStatus(HttpStatus.CREATED)
    public SuccessResponse<UploadSaveResponse> save(
            @AuthenticationPrincipal Long userId, @Parameter(description = "업로드 id") @PathVariable Long id,
            @Valid @RequestBody UploadSaveRequest request) {
        return SuccessResponse.of(uploadSaveService.save(userId, id, request));
    }

    @Operation(summary = "업로드 버리기", description = "확인 대기나 실패한 업로드를 지운다.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "삭제 성공"),
            @ApiResponse(responseCode = "404",
                    description = "`UPLOAD_NOT_FOUND`: 업로드가 없거나, 다른 사용자의 것이거나, 보관 기간이 지났다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class))),
            @ApiResponse(responseCode = "409", description = "`UPLOAD_IN_PROGRESS`: 순서 대기나 처리 중이다.",
                    content = @Content(schema = @Schema(implementation = FailResponse.class)))
    })
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void discard(
            @AuthenticationPrincipal Long userId, @Parameter(description = "업로드 id") @PathVariable Long id) {
        uploadService.discard(userId, id);
    }
}
