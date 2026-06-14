package com.festival.tap.core.domain;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.AssertionsForClassTypes.within;

/**
 * <h1>Unit Tests for PourSession</h1>
 *
 * <p>Verifies the immutable domain record {@link PourSession} behaviour:
 * constructor validation, isOpen flag, duration, volume, and cost calculations.</p>
 *
 * <h2>Test Coverage</h2>
 * <ul>
 *   <li>Constructor validation (null openedAt, closedAt before openedAt)</li>
 *   <li>Open/closed session detection</li>
 *   <li>Duration calculation for closed sessions (snapshot ignored)</li>
 *   <li>Duration calculation for open sessions (uses snapshot)</li>
 *   <li>Validation that snapshot cannot be before openedAt</li>
 *   <li>Volume and cost calculations</li>
 *   <li>Integration scenario with report snapshot</li>
 * </ul>
 */
@DisplayName("PourSession Unit Tests")
class PourSessionTest {

    private static final String TAP_ID = "tap-123";
    private static final double FLOW_VOLUME = 0.064;
    private static final double BEER_PRICE = 12.25;
    private final Instant now = Instant.now();

    // ==================== CONSTRUCTOR VALIDATION ====================

    @Test
    @DisplayName("Constructor throws when openedAt is null")
    void constructorThrowsWhenOpenedAtNull() {
        assertThatThrownBy(() -> new PourSession(TAP_ID, FLOW_VOLUME, null, now, BEER_PRICE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("OpenedAt timestamp is mandatory");
    }

    @Test
    @DisplayName("Constructor throws when closedAt is before openedAt")
    void constructorThrowsWhenClosedAtBeforeOpened() {
        Instant opened = Instant.parse("2026-06-08T10:00:00Z");
        Instant closed = Instant.parse("2026-06-08T09:59:00Z");
        assertThatThrownBy(() -> new PourSession(TAP_ID, FLOW_VOLUME, opened, closed, BEER_PRICE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ClosedAt cannot be before OpenedAt");
    }

    @Test
    @DisplayName("Constructor accepts null closedAt (open session)")
    void constructorAcceptsNullClosedAt() {
        Instant opened = Instant.now();
        PourSession session = new PourSession(TAP_ID, FLOW_VOLUME, opened, null, BEER_PRICE);
        assertThat(session).isNotNull();
        assertThat(session.isOpen()).isTrue();
    }

    @Test
    @DisplayName("Constructor accepts valid closedAt after openedAt")
    void constructorAcceptsValidClosedAt() {
        Instant opened = Instant.parse("2026-06-08T10:00:00Z");
        Instant closed = Instant.parse("2026-06-08T10:00:30Z");
        PourSession session = new PourSession(TAP_ID, FLOW_VOLUME, opened, closed, BEER_PRICE);
        assertThat(session.isOpen()).isFalse();
    }

    // ==================== isOpen() ====================

    @Test
    @DisplayName("isOpen returns true when closedAt is null")
    void isOpenReturnsTrueWhenClosedAtNull() {
        PourSession session = new PourSession(TAP_ID, FLOW_VOLUME, now, null, BEER_PRICE);
        assertThat(session.isOpen()).isTrue();
    }

    @Test
    @DisplayName("isOpen returns false when closedAt is not null")
    void isOpenReturnsFalseWhenClosedAtNotNull() {
        PourSession session = new PourSession(TAP_ID, FLOW_VOLUME, now, now.plusSeconds(10), BEER_PRICE);
        assertThat(session.isOpen()).isFalse();
    }

    // ==================== durationSeconds() ====================

    @Test
    @DisplayName("durationMillis returns correct value for closed session")
    void durationMillisForClosedSession() {
        Instant opened = Instant.parse("2026-06-08T10:00:00Z");
        Instant closed = Instant.parse("2026-06-08T10:00:30Z");
        PourSession session = new PourSession(TAP_ID, FLOW_VOLUME, opened, closed, BEER_PRICE);
        long millis = session.durationMillis(Instant.now());
        assertThat(millis).isEqualTo(30_000L);
    }

    @Test
    @DisplayName("durationMillis returns correct value for open session")
    void durationMillisForOpenSession() {
        Instant opened = Instant.parse("2026-06-08T10:00:00Z");
        Instant snapshot = Instant.parse("2026-06-08T10:00:45Z");
        PourSession session = new PourSession(TAP_ID, FLOW_VOLUME, opened, null, BEER_PRICE);
        long millis = session.durationMillis(snapshot);
        assertThat(millis).isEqualTo(45_000L);
    }

    @Test
    @DisplayName("durationSeconds throws when snapshotAt is before openedAt")
    void durationSecondsThrowsWhenSnapshotBeforeOpened() {
        Instant opened = Instant.parse("2026-06-08T10:00:00Z");
        Instant snapshot = Instant.parse("2026-06-08T09:59:00Z");
        PourSession session = new PourSession(TAP_ID, FLOW_VOLUME, opened, null, BEER_PRICE);
        assertThatThrownBy(() -> session.durationMillis(snapshot))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("snapshotAt cannot be before openedAt");
    }

    @Test
    @DisplayName("Duration less than one second yields non‑zero volume and cost (proportional)")
    void durationLessThanOneSecondNotYieldsZero() {
        Instant opened = Instant.parse("2026-06-09T13:46:29.851Z");
        Instant closed = Instant.parse("2026-06-09T13:46:30.384Z");
        double flowVolume = 0.064;
        double beerPrice = 12.25;
        PourSession session = new PourSession("tap-123", flowVolume, opened, closed, beerPrice);

        Instant snapshot = Instant.now();
        long millis = session.durationMillis(snapshot);
        assertThat(millis).isBetween(530L, 540L);

        double volume = session.totalVolumeDispensed(snapshot);
        assertThat(volume).isEqualTo((millis / 1000.0) * flowVolume, within(1e-9));

        double spent = session.totalSpent(snapshot);
        assertThat(spent).isEqualTo(volume * beerPrice, within(1e-9));
    }

    // ==================== totalVolumeDispensed() ====================

    @Test
    @DisplayName("totalVolumeDispensed calculates correctly for closed session")
    void totalVolumeDispensedForClosedSession() {
        Instant opened = Instant.parse("2026-06-08T10:00:00Z");
        Instant closed = Instant.parse("2026-06-08T10:00:30Z");
        PourSession session = new PourSession(TAP_ID, FLOW_VOLUME, opened, closed, BEER_PRICE);
        double volume = session.totalVolumeDispensed(Instant.now());
        assertThat(volume).isEqualTo(30.0 * FLOW_VOLUME);
    }

    @Test
    @DisplayName("totalVolumeDispensed calculates correctly for open session")
    void totalVolumeDispensedForOpenSession() {
        Instant opened = Instant.parse("2026-06-08T10:00:00Z");
        Instant snapshot = Instant.parse("2026-06-08T10:00:45Z");
        PourSession session = new PourSession(TAP_ID, FLOW_VOLUME, opened, null, BEER_PRICE);
        double volume = session.totalVolumeDispensed(snapshot);
        assertThat(volume).isEqualTo(45.0 * FLOW_VOLUME);
    }

    // ==================== totalSpent() ====================

    @Test
    @DisplayName("totalSpent calculates correctly for closed session")
    void totalSpentForClosedSession() {
        Instant opened = Instant.parse("2026-06-08T10:00:00Z");
        Instant closed = Instant.parse("2026-06-08T10:00:30Z");
        PourSession session = new PourSession(TAP_ID, FLOW_VOLUME, opened, closed, BEER_PRICE);
        double spent = session.totalSpent(Instant.now());
        double expected = 30.0 * FLOW_VOLUME * BEER_PRICE;
        assertThat(spent).isEqualTo(expected);
    }

    @Test
    @DisplayName("totalSpent calculates correctly for closed session (millisecond precision)")
    void totalSpentForClosedSessionMillisecond() {
        Instant opened = Instant.parse("2026-06-08T10:00:00Z");
        Instant closed = Instant.parse("2026-06-08T10:00:30Z");
        double flowVolume = 0.064;
        double price = 12.25;
        PourSession session = new PourSession(TAP_ID, flowVolume, opened, closed, price);
        // Expected volume = 30 sec * 0.064 = 1.92 L
        // Expected cost = 1.92 * 12.25 = 23.52
        double spent = session.totalSpent(Instant.now());
        assertThat(spent).isEqualTo(23.52, within(1e-9));
    }

    @Test
    @DisplayName("totalSpent calculates correctly for open session")
    void totalSpentForOpenSession() {
        Instant opened = Instant.parse("2026-06-08T10:00:00Z");
        Instant snapshot = Instant.parse("2026-06-08T10:00:45Z");
        PourSession session = new PourSession(TAP_ID, FLOW_VOLUME, opened, null, BEER_PRICE);
        double spent = session.totalSpent(snapshot);
        double expected = 45.0 * FLOW_VOLUME * BEER_PRICE;
        assertThat(spent).isEqualTo(expected);
    }

    // ==================== Integration scenario ====================

    @Test
    @DisplayName("Simulate report generation: open session frozen at snapshot")
    void reportGenerationScenario() {
        Instant opened = Instant.parse("2026-06-08T10:00:00Z");
        Instant reportTime = Instant.parse("2026-06-08T10:00:45Z");
        PourSession openSession = new PourSession(TAP_ID, FLOW_VOLUME, opened, null, BEER_PRICE);
        PourSession closedSession = new PourSession(TAP_ID, FLOW_VOLUME,
                Instant.parse("2026-06-08T09:00:00Z"),
                Instant.parse("2026-06-08T09:00:30Z"),
                BEER_PRICE);

        double openSpent = openSession.totalSpent(reportTime);
        double closedSpent = closedSession.totalSpent(reportTime);

        assertThat(openSpent).isEqualTo(45.0 * FLOW_VOLUME * BEER_PRICE);
        assertThat(closedSpent).isEqualTo(30.0 * FLOW_VOLUME * BEER_PRICE);
    }
}