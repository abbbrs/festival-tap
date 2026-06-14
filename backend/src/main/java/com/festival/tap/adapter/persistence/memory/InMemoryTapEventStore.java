package com.festival.tap.adapter.persistence.memory;

import com.festival.tap.core.domain.TapEvent;
import com.festival.tap.core.exception.SequenceConflictException;
import com.festival.tap.core.port.out.TapEventFetchingPort;
import com.festival.tap.core.port.out.TapEventPublishingPort;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * <h1>In-Memory Event Store – Stage‑1 Implementation</h1>
 *
 * <p>This component provides a thread‑safe, ephemeral event store that implements
 * both {@link TapEventPublishingPort} and {@link TapEventFetchingPort}. It is
 * designed exclusively for local development, unit testing, and the MVP (Stage‑1)
 * where no durable persistence is required. All data is stored in JVM memory and
 * is lost when the application stops.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p><b>Infrastructure Adapter (Outbound)</b> – It resides in the
 * {@code adapter.persistence.memory} package and fulfills the outbound port contracts
 * defined in the core. The adapter is activated only when the Spring profile
 * {@code stage-1} is active, ensuring that no production database is accidentally
 * used during early development.</p>
 *
 * <h2>Concurrency Strategy</h2>
 * <p>All collections are thread‑safe:</p>
 * <ul>
 *   <li>{@code eventsByTap} – A {@link ConcurrentHashMap} that stores per‑tap
 *       event lists. Each list is a {@link CopyOnWriteArrayList} which provides
 *       safe iteration even while the list is modified.</li>
 *   <li>{@code sequenceNumbers} – A {@link ConcurrentHashMap} of {@link AtomicLong}
 *       to hold the current sequence number for each tap. AtomicLong guarantees
 *       atomic increments without explicit synchronisation.</li>
 *   <li>{@code processedEventIds} – A {@link ConcurrentHashMap#newKeySet()} used
 *       as a thread‑safe set of already seen event IDs for idempotency.</li>
 * </ul>
 * <p>The {@link #append(TapEvent, long)} method synchronises on the
 * {@code AtomicLong} instance of the tap to perform a compare‑and‑set operation
 * that checks both the expected sequence number and the event’s own sequence number
 * atomically. This prevents concurrent appends from corrupting the stream order
 * or creating gaps.</p>
 *
 * <h2>Limitations (Stage‑1 Only)</h2>
 * <ul>
 *   <li><b>No persistence:</b> All events are lost on application restart. Not
 *       suitable for production.</li>
 *   <li><b>No pagination:</b> {@link #streamForTap(String)} returns the entire
 *       event list at once. For event streams larger than a few thousand events,
 *       this may cause memory pressure.</li>
 *   <li><b>Single JVM:</b> Cannot be shared across multiple instances (no
 *       clustering).</li>
 * </ul>
 * <p>These limitations are intentional for Stage‑1 and will be addressed by
 * Stage‑2 implementations (PostgreSQL, Kafka).</p>
 *
 * <h2>Business Risk if this Adapter is Used in Production</h2>
 * <ul>
 *   <li><b>P0 – Total data loss:</b> A crash or restart would erase all tap
 *       events, making billing, auditing, and state recovery impossible.</li>
 *   <li><b>P1 – Memory exhaustion:</b> Under heavy load, unbounded event lists
 *       could consume all heap memory.</li>
 *   <li><b>P2 – No horizontal scaling:</b> Multiple instances would have
 *       independent, inconsistent event stores.</li>
 * </ul>
 * <p>Therefore, this adapter is strictly guarded by the {@code @Profile("stage-1")}
 * annotation and must never be used with any other profile.</p>
 *
 * @see TapEventPublishingPort
 * @see TapEventFetchingPort
 * @see SequenceConflictException
 */
@Component
@Profile("stage-1")
public class InMemoryTapEventStore implements TapEventPublishingPort, TapEventFetchingPort {

    private final Map<String, List<TapEvent>> eventsByTap = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> sequenceNumbers = new ConcurrentHashMap<>();
    private final Set<UUID> processedEventIds = ConcurrentHashMap.newKeySet();

    /**
     * {@inheritDoc}
     *
     * <p>This implementation performs the following steps:</p>
     * <ol>
     *   <li>Checks that the {@code expectedSequenceNumber} is ≥ 1 and that the
     *       event is not {@code null}.</li>
     *   <li>Verifies that the event’s {@code eventId} has not been seen before
     *       (idempotency). If it has, throws {@link SequenceConflictException}
     *       immediately.</li>
     *   <li>Retrieves or creates an {@link AtomicLong} for the tap’s sequence
     *       counter.</li>
     *   <li>Synchronises on that counter to atomically:
     *       <ul>
     *         <li>Compute the expected next sequence number = {@code current + 1}.</li>
     *         <li>Compare the event’s {@code sequenceNumber} and the
     *             {@code expectedSequenceNumber} parameter with that value.
     *             If either mismatches, throws {@code SequenceConflictException}
     *             and rolls back the idempotency set entry.</li>
     *         <li>If the check passes, appends the event to the per‑tap list
     *             (using a {@link CopyOnWriteArrayList} to preserve thread safety).</li>
     *         <li>Increments the {@code AtomicLong} counter.</li>
     *       </ul>
     *   </li>
     * </ol>
     *
     * @param event                     the immutable domain event to append
     * @param expectedSequenceNumber    the sequence number the caller expects to be the next unused
     * @throws SequenceConflictException if the expected sequence does not match, the event’s own
     *                                   sequence number is wrong, or the event ID is a duplicate
     * @throws IllegalArgumentException if the event is {@code null} or {@code expectedSequenceNumber < 1}
     */
    @Override
    public void append(TapEvent event, long expectedSequenceNumber) {
        Objects.requireNonNull(event, "TapEvent must not be null");
        if (expectedSequenceNumber < 1) {
            throw new IllegalArgumentException("expectedSequenceNumber must be >= 1");
        }

        String tapId = event.tapId();
        long eventSeq = event.sequenceNumber();

        // Idempotency check
        if (!processedEventIds.add(event.eventId())) {
            throw new SequenceConflictException(tapId, expectedSequenceNumber,
                    getCurrentSequenceNumber(tapId));
        }

        AtomicLong currentSeq = sequenceNumbers.computeIfAbsent(tapId, k -> new AtomicLong(0));

        synchronized (currentSeq) {
            long actualNext = currentSeq.get() + 1;
            if (eventSeq != actualNext || expectedSequenceNumber != actualNext) {
                processedEventIds.remove(event.eventId());
                throw new SequenceConflictException(tapId, expectedSequenceNumber, currentSeq.get());
            }

            eventsByTap.compute(tapId, (key, existingList) -> {
                List<TapEvent> newList = (existingList == null)
                        ? new CopyOnWriteArrayList<>()
                        : new CopyOnWriteArrayList<>(existingList);
                newList.add(event);
                return newList;
            });

            currentSeq.incrementAndGet();
        }
    }

    /**
     * {@inheritDoc}
     *
     * <p>This implementation returns the value stored in the tap’s {@link AtomicLong}
     * counter, or {@code 0} if no events have been appended for that tap yet.
     * The operation is atomic and thread‑safe.</p>
     *
     * @param tapId the unique identifier of the tap
     * @return the highest sequence number persisted for the tap, or {@code 0} if none
     * @throws NullPointerException if {@code tapId} is {@code null}
     */
    @Override
    public long getCurrentSequenceNumber(String tapId) {
        Objects.requireNonNull(tapId);
        AtomicLong seq = sequenceNumbers.get(tapId);
        return seq == null ? 0L : seq.get();
    }

    /**
     * {@inheritDoc}
     *
     * <p>This implementation returns an immutable copy of the internal event list
     * for the given tap. The list is sorted in ascending order by sequence number
     * because events are always appended in order. If no events exist, an empty
     * list is returned.</p>
     *
     * <p><b>Note:</b> For large event streams (thousands of events), this method
     * may produce a performance overhead due to copying the entire list. Stage‑2
     * and later implementations should consider pagination or streaming.</p>
     *
     * @param tapId the unique identifier of the tap
     * @return an immutable list of events ordered from oldest to newest; never {@code null}
     * @throws NullPointerException if {@code tapId} is {@code null}
     */
    @Override
    public List<TapEvent> streamForTap(String tapId) {
        Objects.requireNonNull(tapId);
        List<TapEvent> list = eventsByTap.get(tapId);
        return list == null ? Collections.emptyList() : List.copyOf(list);
    }

    public void clear() {
        eventsByTap.clear();
        sequenceNumbers.clear();
        processedEventIds.clear();
    }
}