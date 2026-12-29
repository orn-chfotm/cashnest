package com.cashnest.global.error.exception;

import com.cashnest.global.error.code.ExceptionCode;
import com.cashnest.global.response.FailResponse;
import java.util.List;

public class ApplicationException extends BaseException {

    public ApplicationException(ExceptionCode exceptionCode) {
        super(exceptionCode);
    }

    public ApplicationException(ExceptionCode exceptionCode, Throwable cause) {
        super(exceptionCode, cause);
    }

    // TODO 골격: 구현 단계에서 details를 보관한다
    public ApplicationException(ExceptionCode exceptionCode, List<FailResponse.Detail> details) {
        super(exceptionCode);
    }
}
