package com.festival.tap.core.port.in.command;

import com.festival.tap.core.exception.InvalidTapCommandException;

/**
 * <h1>Create Tap Command</h1>
 *
 * <p>Immutable command that carries the required data to create a new tap dispenser.
 * The only parameter is the flow volume (litres per second), which must be positive.
 * It is created by an inbound adapter (e.g., a REST controller) from an external
 * request and passed to the {@link com.festival.tap.core.port.in.TapCreationUseCase}.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Command Object (Input Data)</b> – This record is part of the inbound port contract.
 * It lives in the core layer (inside the {@code command} subpackage) and carries the
 * necessary data to initialise a new tap. It is structurally validated at construction
 * time; business rules (e.g., uniqueness of ID) are handled by the use case.</p>
 *
 * <h2>Validation Rules</h2>
 * <ul>
 *   <li>{@code flowVolume} must be strictly greater than zero.</li>
 * </ul>
 *
 * <p>The compact constructor throws {@link InvalidTapCommandException} if the condition
 * is violated, ensuring that the use case never receives an invalid flow volume.
 * This exception is mapped to HTTP 400 Bad Request by the global exception handler.</p>
 *
 * <h2>Usage Example</h2>
 * <pre>{@code
 * // In a REST controller:
 * ApiCreateDispenserRequest request = ...;
 * CreateTapCommand command = new CreateTapCommand(request.getFlowVolume());
 * Tap tap = creationUseCase.create(command);
 * }</pre>
 *
 * <h2>Business Risk if Misused</h2>
 * <ul>
 *   <li><b>P0 – Non‑positive flow volume</b> would cause division‑by‑zero or negative
 *       volume calculations in usage events; the command prevents this by rejecting
 *       such values early.</li>
 *   <li><b>P1 – Zero flow volume</b> would mean no beer is ever dispensed, making
 *       the tap useless; validation stops this.</li>
 * </ul>
 *
 * <h2>HTTP Status Mapping</h2>
 * <ul>
 *   <li>Valid command → proceeds to use case</li>
 *   <li>Invalid flowVolume (≤ 0) → {@link InvalidTapCommandException} → 400 Bad Request</li>
 * </ul>
 *
 * @param flowVolume the fixed flow rate of the tap in litres per second (must be > 0)
 *
 * @see com.festival.tap.core.port.in.TapCreationUseCase
 * @see InvalidTapCommandException
 */
public record CreateTapCommand(Double flowVolume) {

    /**
     * Compact constructor enforcing structural validation.
     *
     * @throws InvalidTapCommandException if {@code flowVolume} is less than or equal to zero
     */
    public CreateTapCommand {
        if (flowVolume == null) {
            throw new InvalidTapCommandException("flowVolume is required");
        }
        if (flowVolume <= 0.0) {
            throw new InvalidTapCommandException("flowVolume must be positive, got: " + flowVolume);
        }
    }
}