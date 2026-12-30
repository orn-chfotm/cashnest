package com.cashnest.upload.code;

import com.cashnest.global.error.code.ExceptionCode;
import org.springframework.http.HttpStatus;

public enum UploadExceptionCode implements ExceptionCode {

    UPLOAD_FILE_TYPE_UNSUPPORTED(HttpStatus.BAD_REQUEST,
            "지원하지 않는 파일입니다. jpg, png, xlsx, csv, txt 파일을 올려주세요. HEIC 사진은 jpg나 png로 바꿔 올려주세요."),
    UPLOAD_FILE_UNREADABLE(HttpStatus.BAD_REQUEST,
            "파일을 읽을 수 없습니다. 파일이 깨졌거나 암호가 걸려 있지 않은지 확인해주세요."),
    UPLOAD_IMAGE_RESOLUTION_EXCEEDED(HttpStatus.BAD_REQUEST,
            "사진의 가로·세로 크기가 너무 큽니다. 크기를 줄여 다시 올려주세요."),
    UPLOAD_ROW_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST,
            "한 번에 1,000행까지 올릴 수 있습니다. 파일을 나눠 올려주세요."),
    UPLOAD_COLUMN_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST,
            "열은 100개까지 올릴 수 있습니다. 필요한 열만 남겨 다시 올려주세요."),
    UPLOAD_TEXT_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST,
            "텍스트는 40줄, 4,000자까지 올릴 수 있습니다. 파일을 나눠 올려주세요."),
    UPLOAD_NO_ROWS(HttpStatus.BAD_REQUEST, "등록할 내용이 없습니다. 파일을 확인해주세요."),
    UPLOAD_IN_PROGRESS(HttpStatus.CONFLICT, "처리 중인 업로드가 있습니다. 끝나거나 취소한 뒤 다시 시도해주세요."),
    UPLOAD_REVIEW_LIMIT_EXCEEDED(HttpStatus.CONFLICT,
            "확인을 기다리는 업로드가 10건입니다. 저장하거나 버린 뒤 다시 올려주세요."),
    UPLOAD_QUEUE_FULL(HttpStatus.SERVICE_UNAVAILABLE, "지금은 올린 사람이 많습니다. 잠시 뒤 다시 올려주세요."),
    UPLOAD_NOT_FOUND(HttpStatus.NOT_FOUND, "이미 저장했거나 보관 기간이 지난 결과입니다."),
    UPLOAD_NOT_READY(HttpStatus.CONFLICT, "아직 확인할 수 있는 결과가 없습니다."),
    UPLOAD_ALREADY_FINISHED(HttpStatus.CONFLICT, "이미 처리가 끝난 업로드입니다.");

    private final HttpStatus httpStatus;
    private final String message;

    UploadExceptionCode(HttpStatus httpStatus, String message) {
        this.httpStatus = httpStatus;
        this.message = message;
    }

    @Override
    public HttpStatus getHttpStatus() {
        return httpStatus;
    }

    @Override
    public String getCode() {
        return name();
    }

    @Override
    public String getMessage() {
        return message;
    }
}
