package com.festival.common.exception;

import java.time.Instant;

/**
 * <h1>Standard Error Body for HTTP 4xx/5xx Responses</h1>
 *
 * <p>This record represents the uniform error structure returned to API clients
 * whenever an exception occurs. It extends RFC 7807 "Problem Details for HTTP APIs"
 * with additional fields for correlation tracing and machine‑readable error codes.</p>
 *
 * <p>Example responses:</p>
 *
 * <pre>{@code
 * // 404 Not Found
 * {
 *   "type": "about:blank",
 *   "title": "Not Found",
 *   "status": 404,
 *   "detail": "Dispenser with ID 123 does not exist.",
 *   "instance": "/dispenser/123/status",
 *   "requestId": "550e8400-e29b-41d4-a716-446655440000",
 *   "errorCode": "DISPENSER_NOT_FOUND",
 *   "timestamp": "2026-06-05T10:30:00Z"
 * }
 *
 * // 422 Unprocessable Entity
 * {
 *   "type": "https://api.festival.com/errors/invalid-status-transition",
 *   "title": "Unprocessable Entity",
 *   "status": 422,
 *   "detail": "Cannot close tap because it is already closed.",
 *   "instance": "/dispenser/123/status",
 *   "requestId": "a1b2c3d4-...",
 *   "errorCode": "INVALID_STATUS_TRANSITION",
 *   "timestamp": "2026-06-05T10:31:15Z"
 * }
 *
 * // 500 Internal Server Error (no errorCode)
 * {
 *   "type": "about:blank",
 *   "title": "Internal Server Error",
 *   "status": 500,
 *   "detail": "Internal server error",
 *   "instance": "/dispenser",
 *   "requestId": "f47ac10b-...",
 *   "errorCode": null,
 *   "timestamp": "2026-06-05T10:32:00Z"
 * }
 * }</pre>
 *
 * <h2>Hexagonal Role</h2>
 * <p>Infrastructure DTO – part of the inbound web adapter. Lives in the
 * {@code common} module for consistent error contract across all services.</p>
 *
 * <h2>Business Risk if Misused or Missing</h2>
 * <p>Inconsistent error shapes break API clients. Missing {@code requestId}
 * prevents log correlation. Without {@code errorCode}, automated remediation
 * (e.g., retry on lock failure) is impossible.</p>
 *
 * @param type       URI identifying error type (RFC 7807). Use "about:blank" if no specific URI.
 * @param title      Short human‑readable summary (e.g., "Not Found").
 * @param status     HTTP status code (404, 422, 500, etc.).
 * @param detail     Human‑readable explanation specific to this occurrence.
 * @param instance   Request URI that caused the error.
 * @param requestId  Correlation ID from {@code X-Request-ID} header or generated UUID.
 * @param errorCode  Machine‑readable code (e.g., "DISPENSER_NOT_FOUND"). May be {@code null}.
 * @param timestamp  UTC timestamp when the error occurred (ISO 8601).
 *
 * @see GlobalExceptionHandler
 * @see CorrelationIdFilter
 * @see <a href="https://datatracker.ietf.org/doc/html/rfc7807">RFC 7807</a>
 */
public record ApiError(
        String type,
        String title,
        int status,
        String detail,
        String instance,
        String requestId,
        String errorCode,
        Instant timestamp
) {}