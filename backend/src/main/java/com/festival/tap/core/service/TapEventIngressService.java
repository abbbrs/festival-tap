package com.festival.tap.core.service;

import com.festival.tap.core.domain.TapEvent;
import com.festival.tap.core.exception.*;
import com.festival.tap.core.port.in.TapEventIngressUseCase;
import com.festival.tap.core.port.in.command.TapEventCommand;
import com.festival.tap.core.port.out.TapEventFetchingPort;
import com.festival.tap.core.port.out.TapEventPublishingPort;
import com.festival.tap.core.port.out.TapRegistryPort;

import java.util.List;
import java.util.UUID;

/**
 * <h1>Tap Event Ingress Service – Application Layer (Write Side)</h1>
 *
 * <p>Implements {@link TapEventIngressUseCase}. Processes tap state change commands,
 * validates them against the current state derived from the event stream, and appends
 * new immutable events to the event store.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Application Service</b> – Orchestrates the write flow using outbound ports:
 * {@link TapRegistryPort}, {@link TapEventFetchingPort}, {@link TapEventPublishingPort}.</p>
 */
public class TapEventIngressService implements TapEventIngressUseCase {

    private final TapRegistryPort tapRegistry;
    private final TapEventFetchingPort eventFetchingPort;
    private final TapEventPublishingPort eventPublishingPort;

    public TapEventIngressService(TapRegistryPort tapRegistry,
                                  TapEventFetchingPort eventFetchingPort,
                                  TapEventPublishingPort eventPublishingPort) {
        this.tapRegistry = tapRegistry;
        this.eventFetchingPort = eventFetchingPort;
        this.eventPublishingPort = eventPublishingPort;
    }

    @Override
    public void registerTapState(TapEventCommand command) {
        // 1. Validate tap existence
        if (!tapRegistry.exists(command.tapId())) {
            throw new TapNotFoundException(command.tapId());
        }

        // 2. Derive current state from event stream
        List<TapEvent> events = eventFetchingPort.streamForTap(command.tapId());
        String currentStatus = deriveCurrentStatus(events);

        String requestedStatus = command.normalizedStatus();

        // 3. Business rule validation
        if (requestedStatus.equals("open") && currentStatus.equals("open")) {
            throw new TapAlreadyOpenException(command.tapId());
        }
        if (requestedStatus.equals("close") && currentStatus.equals("close")) {
            throw new TapAlreadyClosedException(command.tapId());
        }

        // 4. Generate next sequence number
        long currentSeq = eventFetchingPort.getCurrentSequenceNumber(command.tapId());
        long nextSeq = currentSeq + 1;

        // 5. Create domain event using the client-provided timestamp
        TapEvent event = new TapEvent(
                nextSeq,
                UUID.randomUUID(),
                command.tapId(),
                requestedStatus,
                command.occurredAt()
        );

        // 6. Append to event store
        eventPublishingPort.append(event, nextSeq);
    }

    private String deriveCurrentStatus(List<TapEvent> events) {
        if (events.isEmpty()) {
            return "close"; // Newly created tap is closed
        }
        // The last event determines the current status
        return events.getLast().status();
    }
}