package com.festival.tap.core.exception;

/**
 * <h1>Sequence Conflict Exception</h1>
 *
 * <p>Thrown by {@link com.festival.tap.core.port.out.TapEventPublishingPort#append(
 * com.festival.tap.core.domain.TapEvent, long)} when the provided
 * {@code expectedSequenceNumber} does not match the current next sequence number of the
 * event stream for the given tap. This indicates that another concurrent command has
 * already appended an event, and the caller must retry with a fresh state.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p>Domain exception – part of the core layer. It signals an infrastructure‑level
 * concurrency conflict, not a business rule violation. The global exception handler
 * maps this exception to HTTP {@code 409 Conflict} with error code
 * {@code SEQUENCE_CONFLICT}.</p>
 *
 * <h2>Business Risk if Handled Incorrectly</h2>
 * <ul>
 *   <li><b>P0 – Lost updates:</b> Ignoring the conflict and proceeding could corrupt
 *       the event stream (duplicate or out‑of‑order sequence numbers).</li>
 *   <li><b>P0 – Infinite retry loops:</b> If the client does not re‑fetch the current
 *       sequence number before retrying, the same conflict will repeat.</li>
 *   <li><b>P1 – Misleading error responses:</b> Mapping to a wrong HTTP status
 *       (e.g., 500) would cause clients to treat transient conflicts as fatal errors.</li>
 * </ul>
 *
 * @see com.festival.tap.core.port.out.TapEventPublishingPort
 * @see com.festival.tap.core.port.out.TapEventFetchingPort
 */
public class SequenceConflictException extends RuntimeException {

    /**
     * Constructs a new sequence conflict exception with a detailed message.
     *
     * @param tapId           the identifier of the tap whose event stream conflicted
     * @param expectedSequence the sequence number that was expected
     * @param actualSequence   the current sequence number of the stream
     */
    public SequenceConflictException(String tapId, long expectedSequence, long actualSequence) {
        super(String.format("Concurrent modification on tap %s: expected sequence %d but current is %d",
                tapId, expectedSequence, actualSequence));
    }

    /**
     * Constructs a new sequence conflict exception with a custom message and cause.
     *
     * @param message the detail message
     * @param cause   the underlying cause
     */
    public SequenceConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
