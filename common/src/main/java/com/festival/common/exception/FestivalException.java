package com.festival.common.exception;

/**
 * <h1>Abstract Base for All Domain Exceptions</h1>
 *
 * <p>All business‑rule violations, invalid state transitions, and domain‑specific
 * errors in the Beer Tap Dispenser system must be expressed as subclasses of
 * {@code FestivalException}. This ensures a clear separation between technical
 * failures (e.g., database connection loss, network timeouts) and business
 * failures (e.g., “dispenser not found”, “invalid status transition”).</p>
 *
 * <p>The global exception handler {@link GlobalExceptionHandler} catches
 * subclasses of this exception and maps them to appropriate HTTP status codes
 * (4xx client errors) with a standard {@link ApiError} response body. By contrast,
 * technical exceptions (e.g., {@code SQLException}, {@code IOException}) are
 * caught separately and result in 500 Internal Server Error.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p>Domain layer – these exceptions are thrown from domain entities, domain
 * services, and application services. They are part of the core business model
 * and must never import any framework or infrastructure classes (no Spring,
 * no JPA, no Kafka).</p>
 *
 * <h2>Implicit Scope: What Belongs in a Subclass</h2>
 * <p>Subclasses should be created for <b>recoverable or expected</b> business
 * failures that a client (or the global handler) can handle explicitly.
 * Examples of correct subclass candidates:</p>
 * <ul>
 *   <li>{@code DispenserNotFoundException} – client requested a non‑existent ID</li>
 *   <li>{@code InvalidStatusTransitionException} – attempt to close an already closed tap</li>
 *   <li>{@code NegativeFlowVolumeException} – creation of a dispenser with illegal flow_volume</li>
 *   <li>{@code UsageEventNotClosedException} – internal inconsistency in usage tracking</li>
 * </ul>
 * <p>Do <b>not</b> subclass {@code FestivalException} for:</p>
 * <ul>
 *   <li>Technical infrastructure failures (use standard runtime exceptions, let global handler map to 500)</li>
 *   <li>Validation errors that are already covered by Jakarta Bean Validation (e.g., {@code @NotNull} violations)</li>
 *   <li>Cases where the error is never meant to be handled by client code (use {@code IllegalArgumentException} or {@code IllegalStateException})</li>
 * </ul>
 *
 * <h2>Business Risk if This Abstraction Is Broken</h2>
 * <p>If domain code throws generic exceptions (e.g., {@code RuntimeException})
 * instead of a {@code FestivalException} subclass, the global exception handler
 * cannot distinguish business errors from technical errors. This leads to:</p>
 * <ul>
 *   <li>Incorrect HTTP status codes (400 vs 500 confusion)</li>
 *   <li>Missing {@code errorCode} in the response, breaking client automation</li>
 *   <li>Log pollution (business errors logged as ERROR instead of WARN)</li>
 * </ul>
 *
 * <h2>Example Usage</h2>
 * <pre>{@code
 * // Domain entity method
 * public Dispenser closeTap() {
 *     if (this.status == Status.CLOSE) {
 *         throw new InvalidStatusTransitionException(
 *             "Cannot close tap with ID " + this.id + " because it is already closed"
 *         );
 *     }
 *     return new Dispenser(this.id, this.flowVolume, Status.CLOSE);
 * }
 *
 * // Global exception handler mapping
 * @ExceptionHandler(InvalidStatusTransitionException.class)
 * public ResponseEntity<ApiError> handleInvalidTransition(
 *         InvalidStatusTransitionException ex, HttpServletRequest request) {
 *     return buildErrorResponse(ex, HttpStatus.UNPROCESSABLE_ENTITY,
 *         "INVALID_STATUS_TRANSITION", request);
 * }
 * }</pre>
 *
 * @see GlobalExceptionHandler
 * @see ApiError
 * @see <a href="https://docs.oracle.com/javase/tutorial/essential/exceptions/">Java Exceptions Tutorial</a>
 */
public abstract class FestivalException extends RuntimeException {

    /**
     * Constructs a new domain exception with the specified detail message.
     *
     * @param message the detail message (saved for later retrieval by {@link #getMessage()})
     */
    protected FestivalException(String message) {
        super(message);
    }

    /**
     * Constructs a new domain exception with the specified detail message and cause.
     *
     * @param message the detail message
     * @param cause   the underlying cause (saved for later retrieval by {@link #getCause()})
     */
    protected FestivalException(String message, Throwable cause) {
        super(message, cause);
    }
}