package com.festival.tap.core.exception;

/**
 * <h1>Tap Already Closed Exception</h1>
 *
 * <p>Thrown when a command attempts to close a tap that is already closed.
 * This indicates a state conflict; the client should not retry the same command.</p>
 *
 * <h2>HTTP Mapping</h2>
 * <ul>
 *   <li>Status Code: <b>409 Conflict</b></li>
 *   <li>Error Code: <b>TAP_ALREADY_CLOSED</b></li>
 * </ul>
 */
public class TapAlreadyClosedException extends FestivalException {

    public TapAlreadyClosedException(String tapId) {
        super("Tap already closed: " + tapId);
    }
}