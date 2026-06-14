package com.festival.tap.core.exception;

/**
 * <h1>Abstract Base for All Domain Exceptions</h1>
 *
 * <p>All business‑rule violations and domain‑specific errors in the Beer Tap Dispenser
 * system must be expressed as subclasses of {@code FestivalException}. This ensures
 * clear separation between expected business errors and technical failures.</p>
 *
 * <p>The global exception handler {@link com.festival.common.exception.GlobalExceptionHandler}
 * maps subclasses of this exception to appropriate HTTP status codes (4xx) with a
 * standard {@link com.festival.common.exception.ApiError} response body.</p>
 *
 * <h2>HTTP Mapping Convention</h2>
 * <ul>
 *   <li>Subclasses representing client errors (bad input) → 400 Bad Request</li>
 *   <li>Subclasses representing resource not found → 404 Not Found</li>
 *   <li>Subclasses representing state conflicts → 409 Conflict</li>
 * </ul>
 *
 * <p>Each subclass must document its intended HTTP status and error code in its Javadoc.</p>
 *
 * @see com.festival.common.exception.GlobalExceptionHandler
 * @see com.festival.common.exception.ApiError
 */
public abstract class FestivalException extends RuntimeException {

    protected FestivalException(String message) {
        super(message);
    }

    protected FestivalException(String message, Throwable cause) {
        super(message, cause);
    }
}
