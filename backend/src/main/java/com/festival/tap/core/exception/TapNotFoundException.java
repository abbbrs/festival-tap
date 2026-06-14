package com.festival.tap.core.exception;

/**
 * <h1>Tap Not Found Exception</h1>
 *
 * <p>Thrown when an operation references a tap identifier that does not exist
 * in the registry. This is a client error: the client provided an invalid ID.</p>
 *
 * <h2>HTTP Mapping</h2>
 * <ul>
 *   <li>Status Code: <b>404 Not Found</b></li>
 *   <li>Error Code: <b>TAP_NOT_FOUND</b></li>
 * </ul>
 *
 * @see com.festival.tap.core.port.out.TapRegistryPort
 */
public class TapNotFoundException extends FestivalException {

    public TapNotFoundException(String tapId) {
        super("Tap not found: " + tapId);
    }

    public TapNotFoundException(String tapId, Throwable cause) {
        super("Tap not found: " + tapId, cause);
    }
}