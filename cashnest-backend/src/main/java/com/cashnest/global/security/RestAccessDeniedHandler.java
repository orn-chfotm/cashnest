package com.cashnest.global.security;

import com.cashnest.global.error.code.SystemExceptionCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** 접근이 거부된 요청(CSRF 검사 실패 등)에 403 FORBIDDEN 응답을 쓴다. */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final SecurityResponseWriter writer;

    public RestAccessDeniedHandler(SecurityResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException e) throws IOException {
        writer.write(response, SystemExceptionCode.FORBIDDEN);
    }
}
