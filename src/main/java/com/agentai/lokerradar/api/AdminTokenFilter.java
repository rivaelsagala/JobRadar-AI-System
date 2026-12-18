package com.agentai.lokerradar.api;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Blocks everything under {@code /api/v1/admin/} unless the bearer token matches. */
@Component
public class AdminTokenFilter extends OncePerRequestFilter {

    private static final String API_PREFIX = "/api/v1/";
    private static final String TELEGRAM_WEBHOOK = "/api/v1/telegram/webhook";

    private final AdminToken adminToken;

    public AdminTokenFilter(AdminToken adminToken) {
        this.adminToken = adminToken;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String path = request.getRequestURI();
        if (!path.startsWith(API_PREFIX) || path.equals(TELEGRAM_WEBHOOK)) {
            chain.doFilter(request, response);
            return;
        }

        if (!adminToken.matches(request.getHeader(HttpHeaders.AUTHORIZATION))) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.TEXT_PLAIN_VALUE);
            response.getWriter().write("unauthorized");
            return;
        }

        chain.doFilter(request, response);
    }
}
