package com.festival.tap.core.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * <h1>Tap Usage Report</h1>
 * <p>An immutable, read-only analytical projection representing the consolidated
 * state, pour telemetry metrics, and commercial calculations for a single tap asset.
 * The report includes a snapshot timestamp at which all open session calculations
 * are based, ensuring deterministic results.</p>
 *
 * <p><b>Invariant:</b> The list of pour sessions must contain at most one open session,
 * and if present, it must be the last element (i.e., the most recent session).</p>
 *
 * @param reportId       The unique identifier of this report instance.
 * @param snapshotAt     The timestamp at which the report was generated; used to
 *                       calculate volume and cost for any open session.
 * @param tapId          The unique identifier for the specific beer dispenser.
 * @param pourSessionList The list of all pouring sessions associated with this tap,
 *                       ordered chronologically (oldest first). At most one session
 *                       may be open, and it must be the last element.
 */
public record TapUsageReport(
        UUID reportId,
        Instant snapshotAt,
        String tapId,
        List<PourSession> pourSessionList
) {

    /**
     * Canonical constructor guard to enforce domain invariants.
     *
     * @throws IllegalArgumentException if tapId is null/blank, list is null,
     *                                  more than one open session exists, or an open
     *                                  session is not the last element.
     */
    public TapUsageReport {
        if (tapId == null || tapId.isBlank()) {
            throw new IllegalArgumentException("Tap ID cannot be null or empty inside a usage report.");
        }
        Objects.requireNonNull(pourSessionList, "Pour session list cannot be null.");
        Objects.requireNonNull(snapshotAt, "Snapshot timestamp cannot be null.");
        Objects.requireNonNull(reportId, "Report ID cannot be null.");

        // Enforce invariant: at most one open session, and if present it's the last
        boolean openFound = false;
        for (int i = 0; i < pourSessionList.size(); i++) {
            PourSession session = pourSessionList.get(i);
            if (session.isOpen()) {
                if (openFound) {
                    throw new IllegalArgumentException("Multiple open sessions found in report.");
                }
                if (i != pourSessionList.size() - 1) {
                    throw new IllegalArgumentException("Open session must be the last element in the list.");
                }
                openFound = true;
            }
        }

        // Defensive copy to ensure the list remains immutable
        pourSessionList = List.copyOf(pourSessionList);
    }

    /**
     * Calculates the total aggregated billing amount for all sessions,
     * using the report's {@code snapshotAt} for open sessions.
     *
     * @return The sum of {@link PourSession#totalSpent(Instant)} across all sessions.
     */
    public double amount() {
        return pourSessionList.stream()
                .mapToDouble(session -> session.totalSpent(snapshotAt))
                .sum();
    }

    /**
     * Helper to check if the tap is currently in an active pouring state.
     *
     * @return true if at least one session in the report is currently open.
     */
    public boolean isTapActive() {
        return pourSessionList.stream().anyMatch(PourSession::isOpen);
    }
}