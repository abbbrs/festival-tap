package com.festival.tap.core.service;

import com.festival.tap.core.domain.TapEvent;
import com.festival.tap.core.exception.*;
import com.festival.tap.core.port.in.command.TapEventCommand;
import com.festival.tap.core.port.out.TapEventFetchingPort;
import com.festival.tap.core.port.out.TapEventPublishingPort;
import com.festival.tap.core.port.out.TapRegistryPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

/**
 * <h1>Unit Tests for TapEventIngressService</h1>
 *
 * <p>Verifies that {@link TapEventIngressService} correctly validates tap
 * existence, derives current state from event stream, enforces business rules
 * (no open on open, no close on close), and appends new events with correct
 * sequence numbers.</p>
 *
 * <h2>Hexagonal Layer Under Test</h2>
 * <p><b>Application Service</b> – Implements {@link com.festival.tap.core.port.in.TapEventIngressUseCase}.</p>
 *
 * <h2>Design – Isolated Unit Tests</h2>
 * <p>All outbound ports are mocked. No Spring context is started.</p>
 *
 * <h2>Test Environment</h2>
 * <p>JUnit 5 + Mockito. Pure unit tests.</p>
 *
 * <h2>Business Risks if these Tests Fail</h2>
 * <ul>
 *   <li><b>P0 – Invalid transitions accepted:</b> Open on open or close on close would corrupt state.</li>
 *   <li><b>P0 – Wrong sequence numbers:</b> Would cause optimistic lock failures or gaps.</li>
 *   <li><b>P1 – Missing tap not detected:</b> Commands for non‑existent taps would be stored.</li>
 * </ul>
 *
 * @see TapEventIngressService
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TapEventIngressService Unit Tests")
class TapEventIngressServiceTest {

    @Mock
    private TapRegistryPort tapRegistry;

    @Mock
    private TapEventFetchingPort eventFetchingPort;

    @Mock
    private TapEventPublishingPort eventPublishingPort;

    private TapEventIngressService service;

    private final String tapId = "tap-123";
    private final String eventId = UUID.randomUUID().toString();

    @BeforeEach
    void setUp() {
        service = new TapEventIngressService(tapRegistry, eventFetchingPort, eventPublishingPort);
    }

    private TapEventCommand createCommand(String status) {
        return new TapEventCommand(eventId, tapId, status, Instant.now());
    }

    // ===================== EXISTENCE CHECK =====================

    @Test
    @DisplayName("Should throw TapNotFoundException when tap does not exist")
    void shouldThrowNotFoundWhenTapMissing() {
        when(tapRegistry.exists(tapId)).thenReturn(false);
        TapEventCommand command = createCommand("open");

        assertThatThrownBy(() -> service.registerTapState(command))
                .isInstanceOf(TapNotFoundException.class)
                .hasMessageContaining(tapId);

        verify(eventFetchingPort, never()).streamForTap(any());
        verify(eventPublishingPort, never()).append(any(), anyLong());
    }

    // ===================== BUSINESS RULE VALIDATION =====================

    @Test
    @DisplayName("Should allow open when current state is close")
    void shouldAllowOpenWhenCurrentIsClose() throws Exception {
        when(tapRegistry.exists(tapId)).thenReturn(true);
        List<TapEvent> events = List.of(
                new TapEvent(1L, UUID.randomUUID(), tapId, "close", Instant.now())
        );
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(events);
        when(eventFetchingPort.getCurrentSequenceNumber(tapId)).thenReturn(1L);

        TapEventCommand command = createCommand("open");
        service.registerTapState(command);

        ArgumentCaptor<TapEvent> eventCaptor = ArgumentCaptor.forClass(TapEvent.class);
        verify(eventPublishingPort).append(eventCaptor.capture(), eq(2L));
        TapEvent appended = eventCaptor.getValue();
        assertThat(appended.status()).isEqualTo("open");
        assertThat(appended.sequenceNumber()).isEqualTo(2L);
    }

    @Test
    @DisplayName("Should reject open when current state is open (TapAlreadyOpenException)")
    void shouldRejectOpenWhenAlreadyOpen() {
        when(tapRegistry.exists(tapId)).thenReturn(true);
        List<TapEvent> events = List.of(
                new TapEvent(1L, UUID.randomUUID(), tapId, "open", Instant.now())
        );
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(events);

        TapEventCommand command = createCommand("open");
        assertThatThrownBy(() -> service.registerTapState(command))
                .isInstanceOf(TapAlreadyOpenException.class)
                .hasMessageContaining(tapId);

        verify(eventPublishingPort, never()).append(any(), anyLong());
    }

    @Test
    @DisplayName("Should allow close when current state is open")
    void shouldAllowCloseWhenCurrentIsOpen() throws Exception {
        when(tapRegistry.exists(tapId)).thenReturn(true);
        List<TapEvent> events = List.of(
                new TapEvent(1L, UUID.randomUUID(), tapId, "open", Instant.now())
        );
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(events);
        when(eventFetchingPort.getCurrentSequenceNumber(tapId)).thenReturn(1L);

        TapEventCommand command = createCommand("close");
        service.registerTapState(command);

        ArgumentCaptor<TapEvent> eventCaptor = ArgumentCaptor.forClass(TapEvent.class);
        verify(eventPublishingPort).append(eventCaptor.capture(), eq(2L));
        assertThat(eventCaptor.getValue().status()).isEqualTo("close");
    }

    @Test
    @DisplayName("Should reject close when current state is close (TapAlreadyClosedException)")
    void shouldRejectCloseWhenAlreadyClosed() {
        when(tapRegistry.exists(tapId)).thenReturn(true);
        List<TapEvent> events = List.of(
                new TapEvent(1L, UUID.randomUUID(), tapId, "close", Instant.now())
        );
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(events);

        TapEventCommand command = createCommand("close");
        assertThatThrownBy(() -> service.registerTapState(command))
                .isInstanceOf(TapAlreadyClosedException.class)
                .hasMessageContaining(tapId);

        verify(eventPublishingPort, never()).append(any(), anyLong());
    }

    // ===================== SEQUENCE NUMBER MANAGEMENT =====================

    @Test
    @DisplayName("Should compute next sequence number correctly")
    void shouldComputeNextSequence() throws Exception {
        when(tapRegistry.exists(tapId)).thenReturn(true);
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(List.of()); // no events
        when(eventFetchingPort.getCurrentSequenceNumber(tapId)).thenReturn(0L);

        TapEventCommand command = createCommand("open");
        service.registerTapState(command);

        verify(eventPublishingPort).append(any(TapEvent.class), eq(1L));
    }

    // ===================== DERIVE CURRENT STATE =====================

    @Test
    @DisplayName("Should derive current state from event stream (multiple events)")
    void shouldDeriveStateFromEventStream() throws Exception {
        when(tapRegistry.exists(tapId)).thenReturn(true);
        List<TapEvent> events = List.of(
                new TapEvent(1L, UUID.randomUUID(), tapId, "close", Instant.now()),
                new TapEvent(2L, UUID.randomUUID(), tapId, "open", Instant.now()),
                new TapEvent(3L, UUID.randomUUID(), tapId, "close", Instant.now())
        );
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(events);
        when(eventFetchingPort.getCurrentSequenceNumber(tapId)).thenReturn(3L);

        TapEventCommand command = createCommand("open");
        service.registerTapState(command);

        verify(eventPublishingPort).append(any(TapEvent.class), eq(4L));
    }

    @Test
    @DisplayName("Should treat empty event stream as closed state")
    void shouldTreatEmptyStreamAsClosed() throws Exception {
        when(tapRegistry.exists(tapId)).thenReturn(true);
        when(eventFetchingPort.streamForTap(tapId)).thenReturn(List.of());
        when(eventFetchingPort.getCurrentSequenceNumber(tapId)).thenReturn(0L);

        TapEventCommand command = createCommand("open");
        service.registerTapState(command);

        verify(eventPublishingPort).append(any(TapEvent.class), eq(1L));
    }
}