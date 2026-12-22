package com.cashnest.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

// @Component가 아니다. SecurityConfig에서 만들어 security 필터 체인에만 등록되도록 한다.
@RequiredArgsConstructor
public class JwtCookieAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider tokenProvider;
    private final SecurityContextRepository contextRepository = new RequestAttributeSecurityContextRepository();

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Cookie cookie = WebUtils.getCookie(request, AuthCookieFactory.ACCESS_TOKEN);
        if (cookie != null) {
            tokenProvider.authenticate(cookie.getValue()).ifPresent(authentication -> {
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
                // SessionManagementFilter가 context를 이미 저장된 것으로 보게 한다. 그래야 이 요청을 새 로그인으로 취급하지 않고,
                // 따라서 XSRF-TOKEN 쿠키도 지우지 않는다(CsrfAuthenticationStrategy).
                contextRepository.saveContext(context, request, response);
            });
        }
        chain.doFilter(request, response);
    }
}
