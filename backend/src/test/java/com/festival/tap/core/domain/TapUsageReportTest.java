package com.festival.tap.core.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * <h1>Unit Tests for TapUsageReport</h1>
 *
 * <p>Verifies the immutable domain record {@link TapUsageReport} behaviour:
 * constructor validation, invariant enforcement (single open session at the end),
 * amount calculation, and active flag.</p>
 */
@DisplayName("TapUsageReport Unit Tests")
class TapUsageReportTest {

    private static final String TAP_ID = "tap-123";
    private static final double FLOW_VOLUME = 0.064;
    private static final double BEER_PRICE = 12.25;
    private final UUID reportId = UUID.randomUUID();
    private final Instant snapshot = Instant.parse("2026-06-08T10:00:00Z");

    private PourSession closedSession(Instant opened, Instant closed) {
        return new PourSession(TAP_ID, FLOW_VOLUME, opened, closed, BEER_PRICE);
    }

    private PourSession openSession(Instant opened) {
        return new PourSession(TAP_ID, FLOW_VOLUME, opened, null, BEER_PRICE);
    }

    // ==================== CONSTRUCTOR VALIDATION ====================

    @Test
    @DisplayName("Constructor throws when tapId is null")
    void constructorThrowsWhenTapIdNull() {
        assertThatThrownBy(() -> new TapUsageReport(reportId, snapshot, null, List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tap ID cannot be null or empty");
    }

    @Test
    @DisplayName("Constructor throws when tapId is blank")
    void constructorThrowsWhenTapIdBlank() {
        assertThatThrownBy(() -> new TapUsageReport(reportId, snapshot, " ", List.of()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Tap ID cannot be null or empty");
    }

    @Test
    @DisplayName("Constructor throws NullPointerException when snapshotAt is null")
    void constructorThrowsWhenSnapshotNull() {
        assertThatThrownBy(() -> new TapUsageReport(reportId, null, TAP_ID, List.of()))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("Snapshot timestamp cannot be null");
    }

    @Test
    @DisplayName("Constructor throws NullPointerException when reportId is null")
    void constructorThrowsWhenReportIdNull() {
        assertThatThrownBy(() -> new TapUsageReport(null, snapshot, TAP_ID, List.of()))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("Report ID cannot be null");
    }

    @Test
    @DisplayName("Constructor throws NullPointerException when pourSessionList is null")
    void constructorThrowsWhenSessionListNull() {
        assertThatThrownBy(() -> new TapUsageReport(reportId, snapshot, TAP_ID, null))
                .isInstanceOf(NullPointerException.class);
    }

    // ==================== INVARIANT: AT MOST ONE OPEN SESSION ====================

    @Test
    @DisplayName("Constructor throws when open session is not the last element (position error)")
    void constructorThrowsWhenOpenSessionNotLast() {
        Instant t1 = Instant.parse("2026-06-08T10:00:00Z");
        Instant t2 = Instant.parse("2026-06-08T10:05:00Z");
        Instant t3 = Instant.parse("2026-06-08T10:10:00Z");
        List<PourSession> sessions = List.of(
                closedSession(t1, t2),
                openSession(t3),
                closedSession(t2, t3)  // closed after open -> invalid
        );
        assertThatThrownBy(() -> new TapUsageReport(reportId, snapshot, TAP_ID, sessions))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Open session must be the last element");
    }

    @Test
    @DisplayName("Constructor throws when multiple open sessions exist (second open not last)")
    void constructorThrowsWhenMultipleOpenSessions() {
        Instant t1 = Instant.parse("2026-06-08T10:00:00Z");
        Instant t2 = Instant.parse("2026-06-08T10:05:00Z");
        List<PourSession> sessions = List.of(openSession(t1), openSession(t2));
        // The first open is not the last element, so the position error is thrown first.
        assertThatThrownBy(() -> new TapUsageReport(reportId, snapshot, TAP_ID, sessions))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Open session must be the last element");
    }

    @Test
    @DisplayName("Constructor accepts zero open sessions")
    void constructorAcceptsZeroOpenSessions() {
        Instant t1 = Instant.parse("2026-06-08T10:00:00Z");
        Instant t2 = Instant.parse("2026-06-08T10:05:00Z");
        List<PourSession> sessions = List.of(
                closedSession(t1, t2),
                closedSession(t2, t2.plusSeconds(30))
        );
        TapUsageReport report = new TapUsageReport(reportId, snapshot, TAP_ID, sessions);
        assertThat(report).isNotNull();
        assertThat(report.isTapActive()).isFalse();
    }

    @Test
    @DisplayName("Constructor accepts single open session as last element")
    void constructorAcceptsOpenSessionAsLast() {
        Instant t1 = Instant.parse("2026-06-08T10:00:00Z");
        Instant t2 = Instant.parse("2026-06-08T10:05:00Z");
        Instant t3 = Instant.parse("2026-06-08T10:10:00Z");
        List<PourSession> sessions = List.of(
                closedSession(t1, t2),
                openSession(t3)
        );
        TapUsageReport report = new TapUsageReport(reportId, snapshot, TAP_ID, sessions);
        assertThat(report).isNotNull();
        assertThat(report.isTapActive()).isTrue();
    }

    // ==================== amount() CALCULATION ====================

    @Test
    @DisplayName("amount() returns sum of totalSpent for all sessions using report snapshot")
    void amountReturnsCorrectSum() {
        Instant t1 = Instant.parse("2026-06-08T10:00:00Z");
        Instant t2 = Instant.parse("2026-06-08T10:00:30Z");
        Instant t3 = Instant.parse("2026-06-08T10:05:00Z");
        Instant reportSnapshot = Instant.parse("2026-06-08T10:05:10Z");

        PourSession closed = closedSession(t1, t2);
        PourSession open = openSession(t3);

        List<PourSession> sessions = List.of(closed, open);
        TapUsageReport report = new TapUsageReport(reportId, reportSnapshot, TAP_ID, sessions);

        double expectedClosed = 30.0 * FLOW_VOLUME * BEER_PRICE;
        long durationOpen = Duration.between(t3, reportSnapshot).toSeconds(); // 10 seconds
        double expectedOpen = durationOpen * FLOW_VOLUME * BEER_PRICE;

        assertThat(report.amount()).isEqualTo(expectedClosed + expectedOpen);
    }

    // ==================== isTapActive() ====================

    @Test
    @DisplayName("isTapActive returns false when no open sessions")
    void isTapActiveFalseWhenNoOpen() {
        Instant t1 = Instant.parse("2026-06-08T10:00:00Z");
        Instant t2 = Instant.parse("2026-06-08T10:00:30Z");
        List<PourSession> sessions = List.of(closedSession(t1, t2));
        TapUsageReport report = new TapUsageReport(reportId, snapshot, TAP_ID, sessions);
        assertThat(report.isTapActive()).isFalse();
    }

    @Test
    @DisplayName("isTapActive returns true when open session exists")
    void isTapActiveTrueWhenOpenExists() {
        Instant t1 = Instant.parse("2026-06-08T10:00:00Z");
        List<PourSession> sessions = List.of(openSession(t1));
        TapUsageReport report = new TapUsageReport(reportId, snapshot, TAP_ID, sessions);
        assertThat(report.isTapActive()).isTrue();
    }

    // ==================== DEFENSIVE COPY ====================

    @Test
    @DisplayName("Constructor makes defensive copy of session list")
    void constructorDefensiveCopy() {
        List<PourSession> original = List.of(closedSession(Instant.now(), Instant.now()));
        TapUsageReport report = new TapUsageReport(reportId, snapshot, TAP_ID, original);
        assertThat(report.pourSessionList()).hasSize(1);
    }
}