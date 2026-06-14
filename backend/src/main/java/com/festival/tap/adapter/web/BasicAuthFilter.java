package com.festival.tap.adapter.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * <h1>Basic Authentication Filter</h1>
 *
 * <p>Protects admin endpoints (POST /dispenser, GET /dispenser, GET /dispenser/{id}/spending)
 * with fixed credentials admin/admax. The public endpoint PUT /dispenser/{id}/status
 * is accessible without authentication.</p>
 **/
@Component
public class BasicAuthFilter extends OncePerRequestFilter {

    private static final String ADMIN_USER = "admin";
    private static final String ADMIN_PASS = "admax";
    private static final String AUTH_HEADER = "Authorization";
    private static final String BASIC_PREFIX = "Basic ";

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String path = request.getRequestURI();

        // Public endpoint – PUT /api/v1/dispenser/{id}/status
        if (isPublicEndpoint(path, request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }

        // Protected endpoints – require Basic Auth
        String authHeader = request.getHeader(AUTH_HEADER);
        if (authHeader == null || !authHeader.startsWith(BASIC_PREFIX)) {
            sendUnauthorized(response);
            return;
        }

        String base64Credentials = authHeader.substring(BASIC_PREFIX.length());
        String credentials = new String(Base64.getDecoder().decode(base64Credentials), StandardCharsets.UTF_8);
        String[] parts = credentials.split(":", 2);
        if (parts.length != 2 || !ADMIN_USER.equals(parts[0]) || !ADMIN_PASS.equals(parts[1])) {
            sendUnauthorized(response);
            return;
        }

        filterChain.doFilter(request, response);
    }

    private boolean isPublicEndpoint(String path, String method) {
        // Allow GET /api/v1/dispenser (list taps) – public
        if (method.equals("GET") && path.matches("^/api/v1/dispenser$")) {
            return true;
        }
        // Allow PUT /api/v1/dispenser/{id}/status (open/close) – public
        return method.equals("PUT") && path.matches("^/api/v1/dispenser/[^/]+/status$");
    }

    private void sendUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setHeader("WWW-Authenticate", "Basic realm=\"Beer Tap Dispenser\"");
        response.setContentType("text/plain");
        response.getWriter().write("Authentication required");
    }
}