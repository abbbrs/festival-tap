package com.festival.tap.adapter.web;

import com.festival.common.exception.ApiError;
import com.festival.common.exception.FestivalException;
import com.festival.common.logging.CorrelationIdUtils;
import com.festival.tap.core.exception.*;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

/**
 * <h1>Unit Tests for GlobalExceptionHandler (Backend)</h1>
 *
 * <p>Verifies that {@link GlobalExceptionHandler} correctly maps all domain‑specific
 * exceptions from the core to the appropriate HTTP status codes, error codes,
 * and response bodies. The handler uses {@link CorrelationIdUtils} to obtain the
 * request ID, which is mocked for deterministic tests.</p>
 *
 * <h2>Test Environment</h2>
 * <p>Pure JUnit 5 + Mockito (static mock). No Spring context started.</p>
 *
 * @see GlobalExceptionHandler
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("GlobalExceptionHandler Unit Tests")
class GlobalExceptionHandlerTest {

    private GlobalExceptionHandler handler;
    private HttpServletRequest request;

    @BeforeEach
    void setUp() {
        handler = new GlobalExceptionHandler();
        MockHttpServletRequest req = new MockHttpServletRequest();
        req.setRequestURI("/test/path");
        request = req;
    }

    // ==================== TAP NOT FOUND ====================

    @Test
    @DisplayName("TapNotFoundException → 404 Not Found with TAP_NOT_FOUND error code")
    void tapNotFoundExceptionMapsTo404() {
        TapNotFoundException ex = new TapNotFoundException("tap-123");
        try (MockedStatic<CorrelationIdUtils> utilities = mockStatic(CorrelationIdUtils.class)) {
            utilities.when(CorrelationIdUtils::get).thenReturn("req-404");
            ResponseEntity<ApiError> response = handler.handleTapNotFound(ex, request);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
            ApiError body = response.getBody();
            assertThat(body).isNotNull();
            assertThat(body.detail()).isEqualTo("Tap not found: tap-123");
            assertThat(body.status()).isEqualTo(404);
            assertThat(body.errorCode()).isEqualTo("TAP_NOT_FOUND");
            assertThat(body.requestId()).isEqualTo("req-404");
        }
    }

    // ==================== STATE CONFLICTS ====================

    @Test
    @DisplayName("TapAlreadyOpenException → 409 Conflict with TAP_ALREADY_OPEN")
    void tapAlreadyOpenExceptionMapsTo409() {
        TapAlreadyOpenException ex = new TapAlreadyOpenException("tap-123");
        try (MockedStatic<CorrelationIdUtils> utilities = mockStatic(CorrelationIdUtils.class)) {
            utilities.when(CorrelationIdUtils::get).thenReturn("req-409-open");
            ResponseEntity<ApiError> response = handler.handleTapAlreadyOpen(ex, request);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            ApiError body = response.getBody();
            assertThat(body.errorCode()).isEqualTo("TAP_ALREADY_OPEN");
            assertThat(body.detail()).isEqualTo("Tap already open: tap-123");
        }
    }

    @Test
    @DisplayName("TapAlreadyClosedException → 409 Conflict with TAP_ALREADY_CLOSED")
    void tapAlreadyClosedExceptionMapsTo409() {
        TapAlreadyClosedException ex = new TapAlreadyClosedException("tap-123");
        try (MockedStatic<CorrelationIdUtils> utilities = mockStatic(CorrelationIdUtils.class)) {
            utilities.when(CorrelationIdUtils::get).thenReturn("req-409-close");
            ResponseEntity<ApiError> response = handler.handleTapAlreadyClosed(ex, request);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            ApiError body = response.getBody();
            assertThat(body.errorCode()).isEqualTo("TAP_ALREADY_CLOSED");
            assertThat(body.detail()).isEqualTo("Tap already closed: tap-123");
        }
    }

    // ==================== INVALID COMMAND ====================

    @Test
    @DisplayName("InvalidTapCommandException → 400 Bad Request with INVALID_TAP_COMMAND")
    void invalidTapCommandExceptionMapsTo400() {
        InvalidTapCommandException ex = new InvalidTapCommandException("flowVolume must be positive");
        try (MockedStatic<CorrelationIdUtils> utilities = mockStatic(CorrelationIdUtils.class)) {
            utilities.when(CorrelationIdUtils::get).thenReturn("req-400");
            ResponseEntity<ApiError> response = handler.handleInvalidTapCommand(ex, request);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            ApiError body = response.getBody();
            assertThat(body.errorCode()).isEqualTo("INVALID_TAP_COMMAND");
            assertThat(body.detail()).isEqualTo("flowVolume must be positive");
        }
    }

    // ==================== CONCURRENCY ====================

    @Test
    @DisplayName("SequenceConflictException → 409 Conflict with SEQUENCE_CONFLICT")
    void sequenceConflictExceptionMapsTo409() {
        SequenceConflictException ex = new SequenceConflictException("tap-123", 2L, 1L);
        try (MockedStatic<CorrelationIdUtils> utilities = mockStatic(CorrelationIdUtils.class)) {
            utilities.when(CorrelationIdUtils::get).thenReturn("req-concurrency");
            ResponseEntity<ApiError> response = handler.handleSequenceConflict(ex, request);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            ApiError body = response.getBody();
            assertThat(body.errorCode()).isEqualTo("SEQUENCE_CONFLICT");
            assertThat(body.detail()).contains("expected sequence 2 but current is 1");
        }
    }

    // ==================== CORRUPTION ====================

    @Test
    @DisplayName("CorruptedEventStreamException → 500 Internal Server Error with CORRUPTED_EVENT_STREAM")
    void corruptedEventStreamExceptionMapsTo500() {
        CorruptedEventStreamException ex = new CorruptedEventStreamException("Duplicate OPEN at ...");
        try (MockedStatic<CorrelationIdUtils> utilities = mockStatic(CorrelationIdUtils.class)) {
            utilities.when(CorrelationIdUtils::get).thenReturn("req-500");
            ResponseEntity<ApiError> response = handler.handleCorruptedEventStream(ex, request);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            ApiError body = response.getBody();
            assertThat(body.errorCode()).isEqualTo("CORRUPTED_EVENT_STREAM");
            assertThat(body.detail()).isEqualTo("Duplicate OPEN at ...");
        }
    }

    // ==================== FALLBACKS ====================

    @Test
    @DisplayName("Generic FestivalException → 400 Bad Request, no error code")
    void genericFestivalExceptionMapsTo400() {
        // Use the common FestivalException (the base class)
        FestivalException ex = new FestivalException("Generic business error") {};
        try (MockedStatic<CorrelationIdUtils> utilities = mockStatic(CorrelationIdUtils.class)) {
            utilities.when(CorrelationIdUtils::get).thenReturn("req-generic");
            ResponseEntity<ApiError> response = handler.handleFestivalException(ex, request);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            ApiError body = response.getBody();
            assertThat(body.errorCode()).isNull();
            assertThat(body.detail()).isEqualTo("Generic business error");
        }
    }

    @Test
    @DisplayName("Unexpected Exception → 500 Internal Server Error, no error code, generic message")
    void unexpectedExceptionMapsTo500() {
        Exception ex = new RuntimeException("Database connection lost");
        try (MockedStatic<CorrelationIdUtils> utilities = mockStatic(CorrelationIdUtils.class)) {
            utilities.when(CorrelationIdUtils::get).thenReturn("req-unexpected");
            ResponseEntity<ApiError> response = handler.handleUnexpectedException(ex, request);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
            ApiError body = response.getBody();
            assertThat(body.errorCode()).isNull();
            assertThat(body.detail()).isEqualTo("Internal server error");
        }
    }
}