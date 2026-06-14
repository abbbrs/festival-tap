package com.festival.common.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * <h1>CorrelationIdFilter – Injects a Unique Request ID into MDC and Response Headers</h1>
 *
 * <p>This filter ensures that every HTTP request processed by the application
 * has a unique correlation ID (request ID). It reads the {@code X-Request-ID}
 * header from the incoming request; if the header is missing or empty, it
 * generates a random {@link UUID}. The ID is then stored in SLF4J's
 * {@link MDC} (Mapped Diagnostic Context) under the key {@value #CORRELATION_ID_KEY}
 * and also added to the response header with the same name.</p>
 *
 * <p>By including the correlation ID in logs (via MDC) and in the response,
 * clients can trace a single request end‑to‑end across distributed log files,
 * error responses, and monitoring dashboards. Every log message produced during
 * the request processing will automatically include this ID if the logging
 * pattern references {@code %X{requestId}}.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p>Runtime infrastructure – an inbound HTTP filter. This filter is part of
 * the web adapter layer and is automatically registered via auto‑configuration
 * (see {@link com.festival.common.config.SharedCommonAutoConfiguration}).
 * It is active in every web module that depends on the {@code common} module,
 * ensuring uniform tracing across all services.</p>
 *
 * <h2>Why a Filter and Not Manual Injection</h2>
 * <p>Using a servlet filter guarantees that <b>every</b> request – including those
 * that never reach a controller (e.g., static resources, authentication failures) –
 * still gets a correlation ID. It also ensures that the ID is available in the
 * MDC from the very beginning of the request lifecycle, including custom filters
 * that execute before controllers.</p>
 *
 * <h2>Thread Safety and Cleanup</h2>
 * <p>MDC is thread‑local. The filter sets the correlation ID at the start of
 * the request and removes it in the {@code finally} block of
 * {@link #doFilterInternal(HttpServletRequest, HttpServletResponse, FilterChain)}.
 * This prevents leak of the ID to subsequent requests processed by the same
 * thread (e.g., in a thread‑pooled servlet container).</p>
 *
 * <h2>Business Risk if This Filter Is Missing or Misconfigured</h2>
 * <ul>
 *   <li><b>Loss of traceability:</b> Without a correlation ID, logs from the
 *       same request cannot be grouped, making debugging of distributed failures
 *       extremely difficult.</li>
 *   <li><b>Broken error responses:</b> The {@code requestId} field in {@link com.festival.common.exception.ApiError}
 *       would be {@code null}, breaking client‑side logging and support workflows.</li>
 *   <li><b>Manual correlation overhead:</b> Support teams would have to rely on
 *       timestamps or IP addresses, which are often insufficient under load.</li>
 * </ul>
 *
 * <h2>Example Usage</h2>
 * <p>In your {@code logback-spring.xml} or {@code application.properties}:</p>
 * <pre>{@code
 * logging.pattern.console=%d{ISO8601} [%thread] %-5level %logger{36} - %X{requestId} - %msg%n
 * }</pre>
 * <p>This will output:</p>
 * <pre>
 * 2026-06-05T10:30:00Z [http-nio-8080-exec-1] INFO  c.f.t.c.DispenserController - 550e8400-e29b-41d4-a716-446655440000 - Dispenser created
 * </pre>
 *
 * <h2>Integration with Global Exception Handler</h2>
 * <p>The {@link com.festival.common.exception.GlobalExceptionHandler} uses
 * {@link CorrelationIdUtils#get()} to retrieve the current correlation ID and
 * includes it in the {@code requestId} field of the {@link com.festival.common.exception.ApiError}
 * response body. This ensures that even error responses carry the trace ID.</p>
 *
 * @see CorrelationIdUtils
 * @see org.slf4j.MDC
 * @see com.festival.common.exception.GlobalExceptionHandler
 * @see com.festival.common.config.SharedCommonAutoConfiguration
 */
public class CorrelationIdFilter extends OncePerRequestFilter {

    /**
     * The MDC key under which the correlation ID is stored.
     * Use {@code %X{requestId}} in your logging pattern to include it.
     */
    public static final String CORRELATION_ID_KEY = "requestId";

    /**
     * The HTTP header name for the correlation ID (request‑scoped).
     * Both request and response use the same header name.
     */
    private static final String HEADER_NAME = "X-Request-ID";

    /**
     * Processes each HTTP request by ensuring a correlation ID is present in MDC
     * and response headers.
     *
     * <p>The algorithm is:</p>
     * <ol>
     *   <li>Read the {@code X-Request-ID} header from the request.</li>
     *   <li>If the header is missing or blank, generate a random UUID.</li>
     *   <li>Store the ID in MDC under {@value #CORRELATION_ID_KEY}.</li>
     *   <li>Set the same ID as the {@code X-Request-ID} response header.</li>
     *   <li>Continue the filter chain (proceed to the next filter or controller).</li>
     *   <li>After the request is processed, remove the ID from MDC (cleanup).</li>
     * </ol>
     *
     * <p>The cleanup in the {@code finally} block is critical to avoid leaking
     * the correlation ID to other requests processed by the same thread.</p>
     *
     * @param request     the HTTP request
     * @param response    the HTTP response
     * @param filterChain the filter chain to continue
     * @throws ServletException if an error occurs during filtering
     * @throws IOException      if an I/O error occurs
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        String correlationId = request.getHeader(HEADER_NAME);
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = UUID.randomUUID().toString();
        }

        MDC.put(CORRELATION_ID_KEY, correlationId);
        response.setHeader(HEADER_NAME, correlationId);

        try {
            filterChain.doFilter(request, response);
        } finally {
            MDC.remove(CORRELATION_ID_KEY);
        }
    }
}