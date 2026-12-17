package com.cashnest.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.WebUtils;

// Not a @Component: it is created in SecurityConfig so it is only registered in the security filter chain.
public class JwtCookieAuthenticationFilter extends OncePerRequestFilter {

    private final JwtTokenProvider tokenProvider;
    private final SecurityContextRepository contextRepository = new RequestAttributeSecurityContextRepository();

    public JwtCookieAuthenticationFilter(JwtTokenProvider tokenProvider) {
        this.tokenProvider = tokenProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        Cookie cookie = WebUtils.getCookie(request, AuthCookieFactory.ACCESS_TOKEN);
        if (cookie != null) {
            tokenProvider.authenticate(cookie.getValue()).ifPresent(authentication -> {
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
                // Lets SessionManagementFilter see the context as already saved, so it does not treat this request as a
                // new login and clear the XSRF-TOKEN cookie (CsrfAuthenticationStrategy).
                contextRepository.saveContext(context, request, response);
            });
        }
        chain.doFilter(request, response);
    }
}
