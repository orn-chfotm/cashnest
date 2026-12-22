package com.cashnest.global.security;

import com.cashnest.global.error.code.SystemExceptionCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/** 로그인하지 않은 요청이 인증이 필요한 API에 오면 401 UNAUTHORIZED 응답을 쓴다. */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final SecurityResponseWriter writer;

    public RestAuthenticationEntryPoint(SecurityResponseWriter writer) {
        this.writer = writer;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException e) throws IOException {
        writer.write(response, SystemExceptionCode.UNAUTHORIZED);
    }
}
