package com.festival.tap.core.exception;

/**
 * <h1>Corrupted Event Stream Exception</h1>
 *
 * <p>Thrown when the event stream for a tap contains an invalid sequence
 * (e.g., two consecutive OPEN events without an intervening CLOSE, or a CLOSE
 * without a preceding OPEN). This indicates data corruption that must be
 * investigated and repaired manually.</p>
 *
 * <h2>HTTP Mapping</h2>
 * <ul>
 *   <li>Status Code: <b>500 Internal Server Error</b> (because the system cannot
 *       recover and produce a correct report).</li>
 *   <li>Error Code: <b>CORRUPTED_EVENT_STREAM</b></li>
 * </ul>
 */
public class CorruptedEventStreamException extends FestivalException {

    public CorruptedEventStreamException(String message) {
        super(message);
    }

    public CorruptedEventStreamException(String message, Throwable cause) {
        super(message, cause);
    }
}
