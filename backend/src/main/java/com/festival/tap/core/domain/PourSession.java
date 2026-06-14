package com.festival.tap.core.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * <h1>Pour Session</h1>
 * <p>An immutable representation of a single beer dispensing event.
 * Captures telemetry metrics and performs commercial calculations based on the
 * duration from the tap opening to its closure.</p>
 *
 * @param tapId         The unique identifier for the specific beer dispenser.
 * @param tapFlowVolume The configured flow rate of the tap in liters per second (L/s).
 * @param openedAt      The exact moment the tap interaction commenced, in UTC.
 * @param closedAt      The exact moment the tap interaction concluded, in UTC (null if currently open).
 * @param beerPrice     The unit price of the beer per liter (currency/L).
 */
public record PourSession(
        String tapId, double tapFlowVolume,
        Instant openedAt,
        Instant closedAt,
        double beerPrice
) {

    /**
     * Canonical constructor guard to enforce domain sanity boundaries.
     *
     * @throws IllegalArgumentException if openedAt is null, or if closedAt is not null and closedAt is before openedAt.
     */
    public PourSession {
        if (openedAt == null) {
            throw new IllegalArgumentException("OpenedAt timestamp is mandatory for a pour session.");
        }
        if (closedAt != null && closedAt.isBefore(openedAt)) {
            throw new IllegalArgumentException("ClosedAt cannot be before OpenedAt.");
        }
    }

    /**
     * Determines if the tap is currently pouring.
     *
     * @return true if the tap has not been closed.
     */
    public boolean isOpen() {
        return Objects.isNull(closedAt);
    }

    /**
     * Calculates the exact duration of the pour in milliseconds (as a long).
     * For closed sessions, the duration is fixed; for open sessions, it is calculated up to the provided snapshot time.
     *
     * @param snapshotAt the time up to which the duration is calculated (for open sessions)
     * @return the duration in milliseconds (non‑negative)
     * @throws IllegalArgumentException if the session is open and snapshotAt is before openedAt
     */
    public long durationMillis(Instant snapshotAt) {
        if (isOpen() && snapshotAt.isBefore(openedAt)) {
            throw new IllegalArgumentException("snapshotAt cannot be before openedAt");
        }
        Instant end = isOpen() ? snapshotAt : closedAt;
        return Duration.between(openedAt, end).toMillis();
    }

    /**
     * Calculates the total volume of beer dispensed in this session.
     *
     * @param snapshotAt the snapshot time for open sessions (ignored for closed sessions)
     * @return total litres dispensed (with millisecond precision)
     */
    public double totalVolumeDispensed(Instant snapshotAt) {
        return (durationMillis(snapshotAt) / 1000.0) * tapFlowVolume;
    }

    /**
     * Calculates the total cost for this session based on volume and price.
     *
     * @param snapshotAt the snapshot time for open sessions (ignored for closed sessions)
     * @return total calculated cost (in euros)
     */
    public double totalSpent(Instant snapshotAt) {
        return totalVolumeDispensed(snapshotAt) * beerPrice;
    }
}