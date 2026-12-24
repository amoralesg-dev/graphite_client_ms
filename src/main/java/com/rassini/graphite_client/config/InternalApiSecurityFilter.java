package com.rassini.graphite_client.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

/**
 * Filtro de seguridad interna S2S (X-Service-Api-Key) y propagación de X-Correlation-Id
 * para los endpoints de consulta de catálogo (/api/v1/suppliers/**).
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class InternalApiSecurityFilter extends OncePerRequestFilter {

    public static final String CORRELATION_HEADER = "X-Correlation-Id";
    public static final String API_KEY_HEADER = "X-Service-Api-Key";

    @Value("${app.internal-api.key:}")
    private String expectedApiKey;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String correlationId = request.getHeader(CORRELATION_HEADER);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }
        MDC.put("correlationId", correlationId);
        response.setHeader(CORRELATION_HEADER, correlationId);

        try {
            String path = request.getRequestURI();
            String contextPath = request.getContextPath() != null ? request.getContextPath() : "";
            String relativePath = path.startsWith(contextPath) ? path.substring(contextPath.length()) : path;

            if (relativePath.startsWith("/api/v1/suppliers")) {
                String providedKey = request.getHeader(API_KEY_HEADER);
                if (expectedApiKey == null || expectedApiKey.isBlank()
                        || providedKey == null || providedKey.isBlank()
                        || !MessageDigest.isEqual(
                                expectedApiKey.getBytes(StandardCharsets.UTF_8),
                                providedKey.getBytes(StandardCharsets.UTF_8))) {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                    response.getWriter().write("{\"error\":\"UNAUTHORIZED\",\"message\":\"Se requiere autenticación S2S válida para consultar el catálogo de proveedores.\"}");
                    return;
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove("correlationId");
        }
    }
}
