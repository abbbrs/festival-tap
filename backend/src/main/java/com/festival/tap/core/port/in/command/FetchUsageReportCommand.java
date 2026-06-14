package com.festival.tap.core.port.in.command;

import com.festival.tap.core.exception.InvalidTapCommandException;

/**
 * <h1>Fetch Usage Report Command</h1>
 *
 * <p>Immutable command that carries the tap identifier for which to fetch
 * the usage and spending report. It is created by an inbound adapter (e.g., a REST controller)
 * from a request path parameter and passed to the
 * {@link com.festival.tap.core.port.in.TapUsageReportFetchingUseCase}.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Command Object (Input Data)</b> – This record is part of the inbound port contract.
 * It lives in the core layer (inside the {@code command} subpackage) and carries the
 * necessary data to identify the target tap. It is structurally validated at construction
 * time, but business rules (e.g., existence of the tap) are handled by the use case.</p>
 *
 * <h2>Validation Rules</h2>
 * <ul>
 *   <li>{@code tapId} must be a non‑blank string.</li>
 * </ul>
 *
 * <p>The compact constructor throws {@link InvalidTapCommandException} if the condition
 * is violated, ensuring that the use case never receives a malformed identifier.
 * This exception is mapped to HTTP 400 Bad Request by the global exception handler.</p>
 *
 * <h2>Usage Example</h2>
 * <pre>{@code
 * // In a REST controller:
 * String tapId = request.getParameter("id");
 * FetchUsageReportCommand command = new FetchUsageReportCommand(tapId);
 * TapUsageReport report = reportUseCase.fetchReportFor(command);
 * }</pre>
 *
 * <h2>Business Risk if Misused</h2>
 * <ul>
 *   <li><b>P0 – Missing or invalid tapId</b> would cause the use case to fail
 *       immediately with a 400 error; without this validation, a blank ID might
 *       reach the registry and cause confusing downstream errors.</li>
 *   <li><b>P1 – Null tapId</b> would crash the use case; the command prevents that
 *       by validating early.</li>
 * </ul>
 *
 * <h2>HTTP Status Mapping</h2>
 * <ul>
 *   <li>Valid command → proceeds to use case</li>
 *   <li>Invalid tapId (null/blank) → {@link InvalidTapCommandException} → 400 Bad Request</li>
 *   <li>Tap not found in registry → {@link com.festival.tap.core.exception.TapNotFoundException} → 404 Not Found</li>
 * </ul>
 *
 * @param tapId the unique identifier of the tap (non‑null, non‑blank)
 *
 * @see com.festival.tap.core.port.in.TapUsageReportFetchingUseCase
 * @see InvalidTapCommandException
 * @see com.festival.tap.core.exception.TapNotFoundException
 */
public record FetchUsageReportCommand(String tapId) {

    /**
     * Compact constructor enforcing structural validation.
     *
     * @throws InvalidTapCommandException if {@code tapId} is {@code null} or blank
     */
    public FetchUsageReportCommand {
        if (tapId == null || tapId.isBlank()) {
            throw new InvalidTapCommandException("tapId must not be null or blank");
        }
    }
}