package com.sg.farmacia.config.monitoring;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * Monitoreo de peticiones HTTP (log de acceso + rendimiento).
 * <ul>
 *   <li>Asigna un ID de correlación (X-Request-Id) que viaja en el MDC: todas las líneas de log de la
 *       petición lo incluyen y se devuelve al cliente para rastrear errores.</li>
 *   <li>Registra método, ruta, estado HTTP y duración de cada llamada a la API.</li>
 *   <li>Marca con WARN las peticiones lentas (umbral {@code app.monitoring.slow-request-ms}).</li>
 * </ul>
 * Los tiempos agregados (percentiles, por endpoint) los publica Actuator en {@code http.server.requests}.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestTracingFilter extends OncePerRequestFilter {

    public static final String MDC_REQUEST_ID = "requestId";
    public static final String HEADER_REQUEST_ID = "X-Request-Id";

    @Value("${app.monitoring.slow-request-ms:1000}")
    private long slowRequestMs = 1000;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String requestId = request.getHeader(HEADER_REQUEST_ID);
        if (requestId == null || !requestId.matches("[A-Za-z0-9-]{8,64}")) {
            requestId = UUID.randomUUID().toString().substring(0, 8);
        }
        MDC.put(MDC_REQUEST_ID, requestId);
        response.setHeader(HEADER_REQUEST_ID, requestId);

        long inicio = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long ms = (System.nanoTime() - inicio) / 1_000_000;
            String uri = request.getRequestURI();
            if (uri.startsWith("/api/")) {
                int status = response.getStatus();
                if (ms >= slowRequestMs) {
                    log.warn("PETICION LENTA {} {} -> {} en {} ms (umbral {} ms)", request.getMethod(), uri, status, ms, slowRequestMs);
                } else if (status >= 500) {
                    log.error("{} {} -> {} en {} ms", request.getMethod(), uri, status, ms);
                } else {
                    log.info("{} {} -> {} en {} ms", request.getMethod(), uri, status, ms);
                }
            }
            MDC.remove(MDC_REQUEST_ID);
        }
    }
}
