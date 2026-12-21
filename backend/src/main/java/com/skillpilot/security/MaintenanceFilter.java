package com.skillpilot.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.skillpilot.entity.SystemMaintenanceState;
import com.skillpilot.service.SystemOperationsService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
@Order(10)
@RequiredArgsConstructor
@Slf4j
public class MaintenanceFilter extends OncePerRequestFilter {

    private final SystemOperationsService systemOperationsService;
    private final ObjectMapper objectMapper;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {

        String path = request.getRequestURI();

        // Always allow health, admin routes, auth login, swagger
        if (path.startsWith("/api/admin/") ||
            path.startsWith("/api/health") ||
            path.equals("/api/auth/login") ||
            path.startsWith("/swagger-ui") ||
            path.startsWith("/v3/api-docs")) {
            filterChain.doFilter(request, response);
            return;
        }

        SystemMaintenanceState state = systemOperationsService.getMaintenanceState();
        if (state != null && state.isMaintenanceMode()) {
            // Check if current user is ADMIN
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            boolean isAdmin = auth != null && auth.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_ADMIN".equalsIgnoreCase(a.getAuthority()));

            if (!isAdmin) {
                log.info("Request to {} blocked by active maintenance mode", path);
                response.setStatus(HttpStatus.SERVICE_UNAVAILABLE.value());
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);

                Map<String, Object> body = new LinkedHashMap<>();
                body.put("timestamp", LocalDateTime.now().toString());
                body.put("status", HttpStatus.SERVICE_UNAVAILABLE.value());
                body.put("code", "MAINTENANCE_MODE");
                body.put("error", "Service Unavailable");
                body.put("message", state.getMaintenanceMessage() != null ? state.getMaintenanceMessage() : "Platform is under scheduled maintenance.");
                body.put("path", path);

                response.getWriter().write(objectMapper.writeValueAsString(body));
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
