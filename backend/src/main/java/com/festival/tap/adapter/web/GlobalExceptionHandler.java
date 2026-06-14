package com.festival.tap.adapter.web;

import com.festival.common.exception.ApiError;
import com.festival.common.exception.FestivalException;
import com.festival.common.logging.CorrelationIdUtils;
import com.festival.tap.core.exception.*;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;

/**
 * <h1>Global Exception Handler – Maps Domain Exceptions to HTTP Responses</h1>
 *
 * <p>This {@link RestControllerAdvice} intercepts exceptions thrown by REST controllers
 * and transforms them into standard {@link ApiError} JSON responses. It handles all
 * domain‑specific exceptions defined in {@code com.festival.tap.core.exception} as well
 * as fallback for unclassified errors.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Infrastructure – Inbound Web Adapter Cross‑Cutting Concern</b><br>
 * The handler resides in the same package as {@link TapController}, close to the
 * web layer it serves. It uses utility classes from the {@code common} module
 * ({@link ApiError}, {@link CorrelationIdUtils}) and maps domain exceptions from
 * the core.</p>
 *
 * <h2>Exception Mappings</h2>
 * <ul>
 *   <li>{@link TapNotFoundException} → 404 Not Found (error code: {@code TAP_NOT_FOUND})</li>
 *   <li>{@link TapAlreadyOpenException} → 409 Conflict (error code: {@code TAP_ALREADY_OPEN})</li>
 *   <li>{@link TapAlreadyClosedException} → 409 Conflict (error code: {@code TAP_ALREADY_CLOSED})</li>
 *   <li>{@link InvalidTapCommandException} → 400 Bad Request (error code: {@code INVALID_TAP_COMMAND})</li>
 *   <li>{@link SequenceConflictException} → 409 Conflict (error code: {@code SEQUENCE_CONFLICT})</li>
 *   <li>{@link CorruptedEventStreamException} → 500 Internal Server Error (error code: {@code CORRUPTED_EVENT_STREAM})</li>
 *   <li>{@link FestivalException} (fallback) → 400 Bad Request (no specific error code)</li>
 *   <li>{@link Exception} (unexpected) → 500 Internal Server Error (generic message)</li>
 * </ul>
 *
 * <h2>Correlation ID</h2>
 * <p>Every error response includes the {@code requestId} obtained from
 * {@link CorrelationIdUtils#get()}, which ties the error to the original request
 * log entry.</p>
 *
 * @see ApiError
 * @see CorrelationIdUtils
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ==================== DOMAIN EXCEPTIONS (4xx/5xx) ====================

    @ExceptionHandler(TapNotFoundException.class)
    public ResponseEntity<ApiError> handleTapNotFound(TapNotFoundException ex, HttpServletRequest request) {
        log.warn("Tap not found: {}", ex.getMessage());
        return buildErrorResponse(ex.getMessage(), HttpStatus.NOT_FOUND, "TAP_NOT_FOUND", request);
    }

    @ExceptionHandler(TapAlreadyOpenException.class)
    public ResponseEntity<ApiError> handleTapAlreadyOpen(TapAlreadyOpenException ex, HttpServletRequest request) {
        log.warn("State conflict: {}", ex.getMessage());
        return buildErrorResponse(ex.getMessage(), HttpStatus.CONFLICT, "TAP_ALREADY_OPEN", request);
    }

    @ExceptionHandler(TapAlreadyClosedException.class)
    public ResponseEntity<ApiError> handleTapAlreadyClosed(TapAlreadyClosedException ex, HttpServletRequest request) {
        log.warn("State conflict: {}", ex.getMessage());
        return buildErrorResponse(ex.getMessage(), HttpStatus.CONFLICT, "TAP_ALREADY_CLOSED", request);
    }

    @ExceptionHandler(InvalidTapCommandException.class)
    public ResponseEntity<ApiError> handleInvalidTapCommand(InvalidTapCommandException ex, HttpServletRequest request) {
        log.warn("Invalid command: {}", ex.getMessage());
        return buildErrorResponse(ex.getMessage(), HttpStatus.BAD_REQUEST, "INVALID_TAP_COMMAND", request);
    }

    @ExceptionHandler(SequenceConflictException.class)
    public ResponseEntity<ApiError> handleSequenceConflict(SequenceConflictException ex, HttpServletRequest request) {
        log.warn("Concurrency conflict: {}", ex.getMessage());
        return buildErrorResponse(ex.getMessage(), HttpStatus.CONFLICT, "SEQUENCE_CONFLICT", request);
    }

    @ExceptionHandler(CorruptedEventStreamException.class)
    public ResponseEntity<ApiError> handleCorruptedEventStream(CorruptedEventStreamException ex, HttpServletRequest request) {
        log.error("Corrupted event stream: {}", ex.getMessage(), ex);
        return buildErrorResponse(ex.getMessage(), HttpStatus.INTERNAL_SERVER_ERROR, "CORRUPTED_EVENT_STREAM", request);
    }

    // ==================== FALLBACK MAPPINGS ====================

    @ExceptionHandler(FestivalException.class)
    public ResponseEntity<ApiError> handleFestivalException(FestivalException ex, HttpServletRequest request) {
        log.warn("Uncategorised festival exception: {}", ex.getMessage());
        return buildErrorResponse(ex.getMessage(), HttpStatus.BAD_REQUEST, null, request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpectedException(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error: {}", ex.getMessage(), ex);
        return buildErrorResponse("Internal server error", HttpStatus.INTERNAL_SERVER_ERROR, null, request);
    }

    // ==================== HELPER ====================

    private ResponseEntity<ApiError> buildErrorResponse(String detail, HttpStatus status, String errorCode, HttpServletRequest request) {
        ApiError error = new ApiError(
                "about:blank",
                status.getReasonPhrase(),
                status.value(),
                detail,
                request.getRequestURI(),
                CorrelationIdUtils.get(),
                errorCode,
                Instant.now()
        );
        return ResponseEntity.status(status).body(error);
    }
}
