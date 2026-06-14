package com.festival.tap.core.port.in.command;

import com.festival.tap.core.exception.InvalidTapCommandException;
import java.time.Instant;
import java.util.Set;

/**
 * <h1>Tap Event Command</h1>
 *
 * <p>An immutable command payload that represents a request to change the operational
 * state of a tap dispenser. It is created by an inbound adapter (e.g., a REST controller)
 * from an external request (e.g., an HTTP body) and then passed to the
 * {@link com.festival.tap.core.port.in.TapEventIngressUseCase} for validation and execution.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Command Object (Input Data)</b> – This record is part of the inbound port contract.
 * It lives in the core layer (inside the {@code command} subpackage) and carries all
 * necessary data to execute a state transition. It is structurally validated at
 * construction time to ensure basic integrity, but business rules (e.g., conflict
 * detection) are handled by the use case.</p>
 *
 * <h2>Validation Rules</h2>
 * <ul>
 *   <li>{@code eventId} must be a non‑blank string (typically a {@link java.util.UUID}).</li>
 *   <li>{@code tapId} must be a non‑blank identifier of the target tap.</li>
 *   <li>{@code status} must be {@code "open"} or {@code "close"} (case‑insensitive).</li>
 *   <li>{@code occurredAt} must not be {@code null} and should represent a valid
 *       point in time (ISO 8601 UTC).</li>
 * </ul>
 *
 * <p>The compact constructor throws {@link InvalidTapCommandException} if any of these
 * conditions is violated, ensuring that the use case never receives malformed data.
 * This exception is mapped to HTTP 400 Bad Request by the global exception handler.</p>
 *
 * <h2>Usage Example</h2>
 * <pre>{@code
 * // In a REST controller:
 * ApiStatusChangeRequest request = ...;
 * TapEventCommand command = new TapEventCommand(
 *     UUID.randomUUID().toString(),
 *     tapId,
 *     request.getStatus(),
 *     request.getUpdatedAt().toInstant()
 * );
 * ingressUseCase.registerTapState(command);
 * }</pre>
 *
 * <h2>Business Risk if Misused</h2>
 * <ul>
 *   <li><b>P0 – Missing or invalid eventId</b> would break idempotency, leading to
 *       duplicate events and incorrect state.</li>
 *   <li><b>P0 – Invalid status</b> (e.g., "half‑open") would bypass business rule
 *       validation if not caught early; the command constructor prevents such values
 *       from ever reaching the use case.</li>
 *   <li><b>P1 – Null occurredAt</b> would make temporal ordering impossible,
 *       breaking session duration calculations.</li>
 * </ul>
 *
 * <h2>HTTP Status Mapping</h2>
 * <ul>
 *   <li>Valid command → proceeds to use case</li>
 *   <li>Any validation failure → {@link InvalidTapCommandException} → 400 Bad Request</li>
 * </ul>
 *
 * @param eventId    the client‑provided or generated unique identifier for idempotency
 * @param tapId      the identifier of the tap to modify
 * @param status     the requested new status (case‑insensitive, must be {@code "open"}
 *                   or {@code "close"})
 * @param occurredAt the client‑provided timestamp of the state change (UTC, ISO 8601)
 *
 * @see com.festival.tap.core.port.in.TapEventIngressUseCase
 * @see InvalidTapCommandException
 */
public record TapEventCommand(
        String eventId,
        String tapId,
        String status,
        Instant occurredAt
) {
    private static final Set<String> ALLOWED_STATUSES = Set.of("open", "close");

    /**
     * Compact constructor enforcing structural validation.
     *
     * @throws InvalidTapCommandException if any required field is null/blank,
     *                                    or the status is not one of the allowed values
     */
    public TapEventCommand {
        if (eventId == null || eventId.isBlank()) {
            throw new InvalidTapCommandException("eventId must not be null or blank");
        }
        if (tapId == null || tapId.isBlank()) {
            throw new InvalidTapCommandException("tapId must not be null or blank");
        }
        if (status == null || status.isBlank()) {
            throw new InvalidTapCommandException("status must not be null or blank");
        }
        if (occurredAt == null) {
            throw new InvalidTapCommandException("occurredAt must not be null");
        }
        String normalized = status.toLowerCase();
        if (!ALLOWED_STATUSES.contains(normalized)) {
            throw new InvalidTapCommandException("status must be 'open' or 'close', got: " + status);
        }
    }

    /**
     * Returns the status in normalized lowercase form.
     *
     * @return {@code "open"} or {@code "close"}
     */
    public String normalizedStatus() {
        return status.toLowerCase();
    }
}