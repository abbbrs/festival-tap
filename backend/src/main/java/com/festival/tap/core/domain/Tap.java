package com.festival.tap.core.domain;

import java.util.UUID;

/**
 * <h1>Tap – Immutable Dispenser Configuration</h1>
 *
 * <p>This record represents the static, immutable configuration of a physical
 * beer tap dispenser. It contains only the attributes that never change over
 * the lifetime of the asset: a unique identifier and its fixed flow volume
 * (litres per second).</p>
 *
 * <p>The current operational state (OPEN or CLOSED) is <strong>not</strong>
 * stored here. Instead, it is derived on demand by replaying the event stream
 * of {@link TapEvent} instances for this tap. This design follows the
 * event‑sourced, append‑only architecture mandated by ADR‑0002 and ADR‑0011.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Domain Entity / Value Object</b> – This record is part of the core
 * domain model. It is immutable, framework‑free, and used by application
 * services to read dispenser configuration. Because it has no mutable state,
 * it never requires optimistic locking.</p>
 *
 * <h2>Immutability Guarantees</h2>
 * <ul>
 *   <li>All fields are final.</li>
 *   <li>The record is immutable after construction.</li>
 *   <li>The {@code id} is generated as a random UUID if not provided, or taken
 *       as given for rehydration.</li>
 * </ul>
 *
 * <h2>Creation Patterns</h2>
 * <ul>
 *   <li><b>New dispenser:</b> Use the factory method {@link #create(double)}.
 *       It generates a new random ID and validates the flow volume.</li>
 *   <li><b>Rehydration from store:</b> Use the canonical constructor
 *       {@link #Tap(String, double)} when loading from a database or event
 *       snapshot.</li>
 * </ul>
 *
 * <h2>Validation</h2>
 * <p>The compact constructor ensures that the {@code flowVolume} is positive
 * and that the {@code id} is not blank.</p>
 *
 * <h2>Business Risk if Misused</h2>
 * <ul>
 *   <li><b>P0 – Using Tap for state:</b> If any code attempts to read or write
 *       a status field on this class, it will not exist. This forces developers
 *       to correctly obtain status from the event store.</li>
 *   <li><b>P1 – Invalid flow volume:</b> Without validation, a dispenser could
 *       be created with zero or negative flow volume, leading to division by
 *       zero or nonsensical calculations. The constructor prevents this.</li>
 * </ul>
 *
 * @param id         the unique identifier of the dispenser (non‑blank)
 * @param flowVolume the fixed flow rate in litres per second (must be > 0)
 *
 * @see TapEvent
 * @see com.festival.tap.core.port.out.TapEventFetchingPort
 * @see com.festival.tap.core.port.in.TapCreationUseCase
 */
public record Tap(String id, double flowVolume) {

    /**
     * Compact constructor enforcing validation.
     *
     * @throws IllegalArgumentException if id is blank or flowVolume ≤ 0
     */
    public Tap {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Tap id must not be null or blank");
        }
        if (flowVolume <= 0.0) {
            throw new IllegalArgumentException("Flow volume must be positive");
        }
    }

    /**
     * Factory method to create a new Tap with a randomly generated UUID.
     *
     * @param flowVolume the flow rate in litres per second (must be > 0)
     * @return a new Tap instance with a random ID
     * @throws IllegalArgumentException if flowVolume ≤ 0
     */
    public static Tap create(double flowVolume) {
        return new Tap(UUID.randomUUID().toString(), flowVolume);
    }

    /**
     * Returns a human‑readable representation of the tap.
     *
     * @return string containing the tap ID (truncated) and flow volume
     */
    @Override
    public String toString() {
        return String.format("Tap{id=%s, flowVolume=%s}",
                id.substring(0, Math.min(8, id.length())), flowVolume);
    }
}