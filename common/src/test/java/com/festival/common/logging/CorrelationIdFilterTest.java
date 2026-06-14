package com.festival.common.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import java.io.IOException;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

/**
 * <h1>CorrelationIdFilterTest – Unit Tests for CorrelationIdFilter</h1>
 *
 * <p>Verifies that {@link CorrelationIdFilter} correctly injects a correlation ID into
 * MDC and response headers. Tests cover header reading, UUID generation, and cleanup.</p>
 *
 * <p>The filter is a servlet filter that runs for every HTTP request. These tests use
 * Mockito to simulate the request, response, and filter chain without any Spring context.</p>
 *
 * <h2>Design – Isolated Component Under Test</h2>
 * <p>The filter is instantiated directly. All dependencies (request, response, filterChain)
 * are mocked. The MDC is checked both during the filter chain execution (via {@code doAnswer})
 * and after the chain completes to verify cleanup.</p>
 *
 * <h2>Hexagonal Layer Under Test</h2>
 * <p>Runtime infrastructure – the filter is an inbound HTTP adapter. These unit tests
 * validate its behaviour without starting a servlet container.</p>
 *
 * <h2>Test Environment</h2>
 * <p>Pure JUnit 5 + Mockito, no Spring context. MDC is cleared before each test.</p>
 *
 * <h2>Business Risks if these Tests Fail</h2>
 * <ul>
 *   <li><b>P0 – Missing correlation ID:</b> Logs cannot be traced, {@link com.festival.common.exception.ApiError}
 *       would lack {@code requestId}, breaking observability.</li>
 *   <li><b>P0 – MDC leak:</b> If MDC is not cleaned up, correlation IDs may bleed between
 *       requests, causing wrong log associations.</li>
 *   <li><b>P1 – Incorrect header propagation:</b> Clients may not receive the expected
 *       {@code X-Request-ID} header, breaking end‑to‑end tracing.</li>
 * </ul>
 *
 * <h2>Test Method Summary</h2>
 *
 * {@link #shouldUseExistingHeaderWhenPresent()}
 * <p>Uses existing X-Request-ID header when present.</p>
 *
 * {@link #shouldGenerateUuidWhenHeaderMissing()}
 * <p>Generates a UUID when X-Request-ID header is missing.</p>
 *
 * {@link #shouldRemoveMdcAfterFilterChain()}
 * <p>Cleans up MDC after the filter chain completes.</p>
 *
 * @see CorrelationIdFilter
 * @see CorrelationIdUtils
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CorrelationIdFilter Unit Tests")
class CorrelationIdFilterTest {

    @Mock
    private HttpServletRequest request;

    @Mock
    private HttpServletResponse response;

    @Mock
    private FilterChain filterChain;

    private CorrelationIdFilter filter;
    private String[] capturedMdcValue = new String[1];

    @BeforeEach
    void setUp() {
        filter = new CorrelationIdFilter();
        MDC.clear();
        capturedMdcValue[0] = null;
    }

    /**
     * Uses existing X-Request-ID header when present.
     *
     * <p><b>Test Scenario:</b> Mock request returns a fixed header value.
     * The filter chain captures the MDC value. Assertions verify that the
     * MDC value equals the header, the response header is set, and the chain is invoked.</p>
     *
     * <p><b>Business risk:</b> If this fails, correlation ID is not stored,
     * breaking log correlation and client tracing.</p>
     *
     * @throws ServletException if the filter fails
     * @throws IOException      if an I/O error occurs
     */
    @Test
    @DisplayName("Uses existing X-Request-ID header when present")
    void shouldUseExistingHeaderWhenPresent() throws ServletException, IOException {
        String existingId = "existing-request-id";
        when(request.getHeader("X-Request-ID")).thenReturn(existingId);

        doAnswer(invocation -> {
            capturedMdcValue[0] = MDC.get(CorrelationIdFilter.CORRELATION_ID_KEY);
            return null;
        }).when(filterChain).doFilter(request, response);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(capturedMdcValue[0]).isEqualTo(existingId);
        verify(response).setHeader("X-Request-ID", existingId);
        verify(filterChain).doFilter(request, response);
    }

    /**
     * Generates a UUID when X-Request-ID header is missing.
     *
     * <p><b>Test Scenario:</b> Mock request returns no header. The filter generates a
     * UUID, stores it in MDC, and sets it as the response header. Captured MDC value
     * is validated as a proper UUID.</p>
     *
     * <p><b>Business risk:</b> If this fails, no correlation ID is created,
     * making request tracing impossible.</p>
     *
     * @throws ServletException if the filter fails
     * @throws IOException      if an I/O error occurs
     */
    @Test
    @DisplayName("Generates a UUID when X-Request-ID header is missing")
    void shouldGenerateUuidWhenHeaderMissing() throws ServletException, IOException {
        when(request.getHeader("X-Request-ID")).thenReturn(null);

        doAnswer(invocation -> {
            capturedMdcValue[0] = MDC.get(CorrelationIdFilter.CORRELATION_ID_KEY);
            return null;
        }).when(filterChain).doFilter(request, response);

        filter.doFilterInternal(request, response, filterChain);

        assertThat(capturedMdcValue[0]).isNotNull();
        assertThat(UUID.fromString(capturedMdcValue[0])).isNotNull();
        ArgumentCaptor<String> headerCaptor = ArgumentCaptor.forClass(String.class);
        verify(response).setHeader(eq("X-Request-ID"), headerCaptor.capture());
        assertThat(headerCaptor.getValue()).isEqualTo(capturedMdcValue[0]);
        verify(filterChain).doFilter(request, response);
    }

    /**
     * Cleans up MDC after the filter chain completes.
     *
     * <p><b>Test Scenario:</b> After the filter processes the request, the MDC
     * key is checked; it must be null, proving cleanup in the {@code finally} block.</p>
     *
     * <p><b>Business risk:</b> If this fails, correlation IDs leak between requests,
     * causing wrong log associations and potential security issues.</p>
     *
     * @throws ServletException if the filter fails
     * @throws IOException      if an I/O error occurs
     */
    @Test
    @DisplayName("Cleans up MDC after the filter chain completes")
    void shouldRemoveMdcAfterFilterChain() throws ServletException, IOException {
        when(request.getHeader("X-Request-ID")).thenReturn("some-id");

        filter.doFilterInternal(request, response, filterChain);

        assertThat(MDC.get(CorrelationIdFilter.CORRELATION_ID_KEY)).isNull();
    }
}