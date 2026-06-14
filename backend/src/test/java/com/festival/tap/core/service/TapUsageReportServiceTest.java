package com.festival.tap.core.service;

import com.festival.tap.core.domain.*;
import com.festival.tap.core.exception.CorruptedEventStreamException;
import com.festival.tap.core.exception.TapNotFoundException;
import com.festival.tap.core.port.in.command.FetchUsageReportCommand;
import com.festival.tap.core.port.out.PricingPort;
import com.festival.tap.core.port.out.TapEventFetchingPort;
import com.festival.tap.core.port.out.TapRegistryPort;
import com.festival.tap.core.port.out.TimeProviderPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * <h1>Unit Tests for TapUsageReportService</h1>
 *
 * <p>Verifies that {@link TapUsageReportService} correctly fetches tap configuration,
 * replays event streams, builds pour sessions, detects malformed streams, and
 * computes aggregated spending using a fixed snapshot time provided by
 * {@link TimeProviderPort}.</p>
 *
 * <h2>What is tested (and what is not)</h2>
 * <ul>
 *   <li><b>Tested:</b> existence check, event stream retrieval, session count,
 *       openedAt/closedAt timestamps, detection of duplicate OPEN and orphan CLOSE,
 *       inclusion of an open session at the end, and <b>deterministic calculation
 *       of total volume and spent</b> (thanks to a {@code TimeProviderPort}).
 *   <li><b>Not tested:</b> The internal reduction logic of {@code PourSession}
 *       (covered by {@link PourSessionTest}) or the aggregation in
 *       {@link TapUsageReport} (covered by {@link TapUsageReportTest}).
 * </ul>
 *
 * <h2>Hexagonal Layer Under Test</h2>
 * <p><b>Application Service</b> – Implements {@link com.festival.tap.core.port.in.TapUsageReportFetchingUseCase}.</p>
 *
 * <h2>Design – Isolated Unit Tests</h2>
 * <p>All outbound ports are mocked. The {@code TimeProviderPort} is implemented
 * as an anonymous class that returns a fixed {@link Instant}, making every test fully
 * deterministic. No Spring context is started.</p>
 *
 * <h2>Test Environment</h2>
 * <p>JUnit 5 + Mockito. Pure unit tests.</p>
 *
 * <h2>Business Risks if these Tests Fail</h2>
 * <ul>
 *   <li><b>P0 – Incorrect pairing of open/close events</b> → wrong session boundaries,
 *       leading to financial errors.
 *   <li><b>P0 – Missing tap not detected</b> → 404 not thrown, would produce empty report.
 *   <li><b>P0 – Silent corruption</b> → malformed streams must be detected and reported,
 *       not silently fixed.
 *   <li><b>P0 – Non‑deterministic reports</b> → Without a fixed time provider, the tests
 *       would be flaky; this design prevents that.
 * </ul>
 *
 * @see TapUsageReportService
 * @see TimeProviderPort
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TapUsageReportService Unit Tests")
class TapUsageReportServiceTest {

    @Mock
    private TapRegistryPort tapRegistry;

    @Mock
    private TapEventFetchingPort eventFetchingPort;

    @Mock
    private PricingPort pricingPort;

    private TapUsageReportService service;

    private final String tapId = "tap-123";
    private final double flowVolume = 0.064;
    private final double pricePerLiter = 12.25;
    private final Instant fixedSnapshot = Instant.parse("2026-06-08T10:00:00Z");

    @BeforeEach
    void setUp() {
        // Explicit anonymous class to provide fixed time – avoids any lambda issues
        TimeProviderPort fixedTimeProvider = new TimeProviderPort() {
            @Override
            public Instant now() {
                return fixedSnapshot;
            }
        };
        service = new TapUsageReportService(tapRegistry, eventFetchingPort, pricingPort, fixedTimeProvider);
    }

    private FetchUsageReportCommand createCommand() {
        return new FetchUsageReportCommand(tapId);
    }

    private TapEvent createEvent(String status, long seq, Instant occurredAt) {
        return new TapEvent(seq, UUID.randomUUID(), tapId, status, occurredAt);
    }

    // ==================== EXISTENCE CHECK ====================

    @Test
    @DisplayName("Should throw TapNotFoundException when tap does not exist")
    void shouldThrowNotFoundWhenTapMissing() {
        when(tapRegistry.findById(tapId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.fetchReportFor(createCommand()))
                .isInstanceOf(TapNotFoundException.class)
                .hasMessageContaining(tapId);

        verify(eventFetchingPort, never()).streamForTap(any());
    }

    // ==================== EMPTY EVENT STREAM ====================

    @Test
    @DisplayName("Should return empty report when no events exist")
    void shouldReturnEmptyReportWhenNoEvents() {
        Tap tap = new Tap(tapId, flowVolume);
        when(tapRegistry.findById(tapId)).thenReturn(Optional.of(tap));
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(List.of());

        TapUsageReport report = service.fetchReportFor(createCommand());

        assertThat(report).isNotNull();
        assertThat(report.tapId()).isEqualTo(tapId);
        assertThat(report.pourSessionList()).isEmpty();
        assertThat(report.amount()).isZero();
    }

    // ==================== HAPPY PATH: ALTERNATING EVENTS ====================

    @Test
    @DisplayName("Should build correct sessions and calculate totals deterministically")
    void shouldBuildSessionsAndCalculateTotals() {
        Tap tap = new Tap(tapId, flowVolume);
        when(tapRegistry.findById(tapId)).thenReturn(Optional.of(tap));
        when(pricingPort.getPricePerLiter()).thenReturn(pricePerLiter);

        Instant t0 = Instant.parse("2026-06-08T09:59:00Z");
        Instant t1 = Instant.parse("2026-06-08T09:59:30Z");
        Instant t2 = Instant.parse("2026-06-08T09:59:40Z");

        List<TapEvent> events = List.of(
                createEvent("open", 1L, t0),
                createEvent("close", 2L, t1),
                createEvent("open", 3L, t2)
        );
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(events);

        TapUsageReport report = service.fetchReportFor(createCommand());

        List<PourSession> sessions = report.pourSessionList();
        assertThat(sessions).hasSize(2);

        // Closed session
        PourSession closed = sessions.get(0);
        assertThat(closed.openedAt()).isEqualTo(t0);
        assertThat(closed.closedAt()).isEqualTo(t1);
        assertThat(closed.totalVolumeDispensed(fixedSnapshot)).isEqualTo(30 * flowVolume);
        assertThat(closed.totalSpent(fixedSnapshot)).isEqualTo(30 * flowVolume * pricePerLiter);

        // Open session
        PourSession open = sessions.get(1);
        assertThat(open.openedAt()).isEqualTo(t2);
        assertThat(open.closedAt()).isNull();
        long openDuration = Duration.between(t2, fixedSnapshot).toSeconds();
        assertThat(open.totalVolumeDispensed(fixedSnapshot)).isEqualTo(openDuration * flowVolume);
        assertThat(open.totalSpent(fixedSnapshot)).isEqualTo(openDuration * flowVolume * pricePerLiter);

        double expectedTotal = (30 + openDuration) * flowVolume * pricePerLiter;
        assertThat(report.amount()).isEqualTo(expectedTotal);
    }

    // ==================== CORRUPTION DETECTION ====================

    @Test
    @DisplayName("Should throw CorruptedEventStreamException on duplicate open events")
    void shouldThrowExceptionOnDuplicateOpen() {
        Tap tap = new Tap(tapId, flowVolume);
        when(tapRegistry.findById(tapId)).thenReturn(Optional.of(tap));

        Instant t0 = Instant.parse("2026-06-08T10:00:00Z");
        Instant t1 = Instant.parse("2026-06-08T10:00:10Z");
        Instant t2 = Instant.parse("2026-06-08T10:00:20Z");

        List<TapEvent> events = List.of(
                createEvent("open", 1L, t0),
                createEvent("open", 2L, t1),
                createEvent("close", 3L, t2)
        );
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(events);

        assertThatThrownBy(() -> service.fetchReportFor(createCommand()))
                .isInstanceOf(CorruptedEventStreamException.class)
                .hasMessageContaining("duplicate OPEN");
    }

    @Test
    @DisplayName("Should throw CorruptedEventStreamException on orphan close event")
    void shouldThrowExceptionOnOrphanClose() {
        Tap tap = new Tap(tapId, flowVolume);
        when(tapRegistry.findById(tapId)).thenReturn(Optional.of(tap));

        Instant t0 = Instant.parse("2026-06-08T10:00:00Z");
        Instant t1 = Instant.parse("2026-06-08T10:00:10Z");

        List<TapEvent> events = List.of(
                createEvent("close", 1L, t0),
                createEvent("open", 2L, t1)
        );
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(events);

        assertThatThrownBy(() -> service.fetchReportFor(createCommand()))
                .isInstanceOf(CorruptedEventStreamException.class)
                .hasMessageContaining("CLOSE without OPEN");
    }

    // ==================== OPEN SESSION AT END ====================

    @Test
    @DisplayName("Should include open session when event stream ends with OPEN")
    void shouldIncludeOpenSessionWhenStreamEndsWithOpen() {
        Tap tap = new Tap(tapId, flowVolume);
        when(tapRegistry.findById(tapId)).thenReturn(Optional.of(tap));
        when(pricingPort.getPricePerLiter()).thenReturn(pricePerLiter);

        Instant t0 = Instant.parse("2026-06-08T09:59:40Z");
        List<TapEvent> events = List.of(createEvent("open", 1L, t0));
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(events);

        TapUsageReport report = service.fetchReportFor(createCommand());

        assertThat(report.pourSessionList()).hasSize(1);
        PourSession session = report.pourSessionList().getFirst();
        assertThat(session.openedAt()).isEqualTo(t0);
        assertThat(session.closedAt()).isNull();

        long expectedDuration = Duration.between(t0, fixedSnapshot).toSeconds();
        assertThat(session.totalVolumeDispensed(fixedSnapshot)).isEqualTo(expectedDuration * flowVolume);
        assertThat(session.totalSpent(fixedSnapshot)).isEqualTo(expectedDuration * flowVolume * pricePerLiter);
        assertThat(report.amount()).isEqualTo(session.totalSpent(fixedSnapshot));
    }
}