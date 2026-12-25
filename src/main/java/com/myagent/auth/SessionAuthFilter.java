package com.myagent.auth;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SessionAuthFilter extends OncePerRequestFilter {

    public static final String ENGINEER_ID_ATTRIBUTE = "engineerId";

    private final AuthService authService;

    public SessionAuthFilter(AuthService authService) {
        this.authService = authService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();
        if (!path.startsWith("/api/v1/") || isPublic(request, path)) {
            filterChain.doFilter(request, response);
            return;
        }
        String token = bearerToken(request);
        if (token == null) {
            unauthorized(response);
            return;
        }
        var engineerId = authService.authenticate(token);
        if (engineerId.isEmpty()) {
            unauthorized(response);
            return;
        }
        request.setAttribute(ENGINEER_ID_ATTRIBUTE, engineerId.get());
        filterChain.doFilter(request, response);
    }

    private boolean isPublic(HttpServletRequest request, String path) {
        return HttpMethod.GET.matches(request.getMethod()) && "/api/v1/health".equals(path)
                || HttpMethod.POST.matches(request.getMethod()) && "/api/v1/auth/login".equals(path);
    }

    private String bearerToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            return null;
        }
        String token = header.substring("Bearer ".length()).trim();
        return token.isEmpty() ? null : token;
    }

    private void unauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.getWriter().write("{\"error\":\"unauthorized\"}");
    }
}
