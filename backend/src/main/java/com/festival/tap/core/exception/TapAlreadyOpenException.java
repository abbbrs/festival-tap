package com.festival.tap.core.exception;

/**
 * <h1>Tap Already Open Exception</h1>
 *
 * <p>Thrown when a command attempts to open a tap that is already open.
 * This indicates a state conflict; the client should not retry the same command.</p>
 *
 * <h2>HTTP Mapping</h2>
 * <ul>
 *   <li>Status Code: <b>409 Conflict</b></li>
 *   <li>Error Code: <b>TAP_ALREADY_OPEN</b></li>
 * </ul>
 */
public class TapAlreadyOpenException extends FestivalException {

    public TapAlreadyOpenException(String tapId) {
        super("Tap already open: " + tapId);
    }
}