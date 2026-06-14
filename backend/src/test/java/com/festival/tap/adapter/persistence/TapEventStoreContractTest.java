package com.festival.tap.adapter.persistence;

import com.festival.tap.adapter.persistence.memory.InMemoryTapEventStore;
import com.festival.tap.core.domain.TapEvent;
import com.festival.tap.core.exception.SequenceConflictException;
import com.festival.tap.core.port.out.TapEventFetchingPort;
import com.festival.tap.core.port.out.TapEventPublishingPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * <h1>Contract Test Suite for TapEvent Store Ports</h1>
 *
 * <p>This abstract test class defines the <strong>mandatory behaviour</strong>
 * that every implementation of {@link TapEventPublishingPort} and
 * {@link TapEventFetchingPort} must satisfy. Any concrete event store
 * (in‑memory, PostgreSQL, Kafka + materialised view) must extend this class
 * and provide its component instances. If the test passes for a given
 * implementation, that implementation is considered contract‑compliant.</p>
 *
 * <p>The tests cover all critical aspects of an append‑only event store with
 * optimistic concurrency control: basic appending and retrieval, sequence
 * number management, conflict detection (wrong expected sequence), idempotency
 * (duplicate event ID), handling of non‑existent streams, and concurrent
 * append behaviour.</p>
 *
 * <h2>Hexagonal Role</h2>
 * <p>This test belongs to the <strong>test infrastructure</strong> layer but
 * acts as a <strong>driving contract</strong> for outbound ports. It ensures
 * that the infrastructure adapters (which implement the ports) behave
 * correctly, regardless of the underlying technology. By reusing the same
 * contract test for all implementations, we guarantee that Stage‑1 (in‑memory),
 * Stage‑2 (PostgreSQL), and Stage‑3 (Kafka + read‑model) are interchangeable
 * from the core’s perspective.</p>
 *
 * <h2>How to Use This Contract Test</h2>
 * <ol>
 *   <li><b>Create a concrete test class</b> for your implementation, e.g.,
 *       {@code InMemoryTapEventStoreTest} or {@code PostgresTapEventStoreTest}.</li>
 *   <li><b>Extend this class</b> and implement the abstract methods
 *       {@link #getPublishingPort()} and {@link #getFetchingPort()} to return
 *       the actual instances of the store under test.</li>
 *   <li><b>Run the test</b>. All test methods defined here will be executed
 *       against your implementation. If any fails, your implementation does
 *       not conform to the required contract.</li>
 * </ol>
 *
 * <p><b>Important:</b> Do not override or modify the test methods in the
 * concrete subclass – they are inherited and should pass unchanged. If you
 * need to add implementation‑specific tests, create separate test methods
 * inside the subclass, but never alter the inherited contract tests.</p>
 *
 * <h2>Test Scenarios Covered</h2>
 * <ul>
 *   <li>{@link #shouldAppendAndFetch()} – Verifies that events are stored
 *       and retrieved in correct order.</li>
 *   <li>{@link #shouldReturnCurrentSequenceNumber()} – Checks that the
 *       sequence number counter advances correctly.</li>
 *   <li>{@link #shouldRejectWrongExpectedSequence()} – Ensures optimistic
 *       locking rejects an append with an outdated expected sequence number.</li>
 *   <li>{@link #shouldRejectDuplicateEventId()} – Verifies idempotency:
 *       the same {@code eventId} cannot be appended twice.</li>
 *   <li>{@link #shouldReturnEmptyListForNonExistentTap()} – Confirms that
 *       querying an unknown tap returns an empty list, not {@code null}.</li>
 *   <li>{@link #concurrentAppends_shouldAllowOnlyOneSuccess()} – Simulates
 *       multiple concurrent appends to the same tap and ensures that exactly
 *       one succeeds while the others receive a
 *       {@link SequenceConflictException}.</li>
 * </ul>
 *
 * <h2>Business Risk if a Store Implementation Fails These Tests</h2>
 * <ul>
 *   <li><b>P0 – Event order corruption:</b> If events are returned out of order,
 *       the core will rebuild an incorrect state, leading to wrong billing and
 *       operational decisions.</li>
 *   <li><b>P0 – Lost updates:</b> Without proper sequence checks, concurrent
 *       appends may produce duplicates or gaps, breaking the deterministic
 *       event stream.</li>
 *   <li><b>P0 – Idempotency failure:</b> If duplicate event IDs are accepted,
 *       the same physical action may be charged multiple times.</li>
 *   <li><b>P1 – Null instead of empty list:</b> Clients expecting an immutable
 *       empty list may crash on {@code null}.</li>
 * </ul>
 *
 * <h2>Evolution Across Stages</h2>
 * <p>This contract test remains unchanged from Stage‑1 to Stage‑3. It is
 * executed against:</p>
 * <ul>
 *   <li><b>Stage‑1:</b> {@code InMemoryTapEventStore} (ephemeral, single‑node).</li>
 *   <li><b>Stage‑2:</b> PostgreSQL-backed store (durable, transactional).</li>
 *   <li><b>Stage‑3:</b> Kafka + materialised view store (distributed, eventually
 *       consistent). The test’s concurrency section may need adjustments for
 *       eventual consistency, but the core sequential contract must still hold.</li>
 * </ul>
 *
 * @see com.festival.tap.core.port.out.TapEventPublishingPort
 * @see com.festival.tap.core.port.out.TapEventFetchingPort
 * @see InMemoryTapEventStore
 */
public abstract class TapEventStoreContractTest {

    protected TapEventPublishingPort publishingPort;
    protected TapEventFetchingPort fetchingPort;

    /**
     * Returns the concrete implementation of the write port to be tested.
     *
     * @return an instance of {@link TapEventPublishingPort} (e.g., in‑memory store)
     */
    protected abstract TapEventPublishingPort getPublishingPort();

    /**
     * Returns the concrete implementation of the read port to be tested.
     *
     * @return an instance of {@link TapEventFetchingPort} (e.g., in‑memory store)
     */
    protected abstract TapEventFetchingPort getFetchingPort();

    @BeforeEach
    void setUp() {
        this.publishingPort = getPublishingPort();
        this.fetchingPort = getFetchingPort();
    }

    private TapEvent createEvent(String tapId, long seq) {
        return new TapEvent(seq, UUID.randomUUID(), tapId, "OPEN", Instant.now());
    }

    /**
     * Verifies that appending two events to a tap results in both events being
     * returned in ascending order.
     */
    @Test
    @DisplayName("Should append and fetch events in ascending order")
    void shouldAppendAndFetch() {
        String tapId = "tap-1";
        TapEvent event1 = createEvent(tapId, 1);
        TapEvent event2 = createEvent(tapId, 2);

        publishingPort.append(event1, 1);
        publishingPort.append(event2, 2);

        List<TapEvent> events = fetchingPort.streamForTap(tapId);
        assertThat(events).containsExactly(event1, event2);
    }

    /**
     * Checks that {@link TapEventFetchingPort#getCurrentSequenceNumber(String)}
     * returns the correct value after each append.
     */
    @Test
    @DisplayName("Should return current sequence number correctly")
    void shouldReturnCurrentSequenceNumber() {
        String tapId = "tap-2";
        assertThat(fetchingPort.getCurrentSequenceNumber(tapId)).isZero();

        publishingPort.append(createEvent(tapId, 1), 1);
        assertThat(fetchingPort.getCurrentSequenceNumber(tapId)).isEqualTo(1);

        publishingPort.append(createEvent(tapId, 2), 2);
        assertThat(fetchingPort.getCurrentSequenceNumber(tapId)).isEqualTo(2);
    }

    /**
     * Ensures that an append with an {@code expectedSequenceNumber} that does not
     * match the next expected sequence is rejected with a
     * {@link SequenceConflictException}.
     */
    @Test
    @DisplayName("Should reject event with wrong expected sequence number")
    void shouldRejectWrongExpectedSequence() {
        String tapId = "tap-3";
        TapEvent event = createEvent(tapId, 1);

        assertThatThrownBy(() -> publishingPort.append(event, 2))
                .isInstanceOf(SequenceConflictException.class);
        assertThat(fetchingPort.streamForTap(tapId)).isEmpty();
        assertThat(fetchingPort.getCurrentSequenceNumber(tapId)).isZero();
    }

    /**
     * Verifies idempotency: attempting to append an event with the same
     * {@code eventId} a second time must throw a
     * {@link SequenceConflictException} and not change the stored stream.
     */
    @Test
    @DisplayName("Should reject duplicate eventId (idempotency)")
    void shouldRejectDuplicateEventId() {
        String tapId = "tap-4";
        TapEvent event = createEvent(tapId, 1);
        publishingPort.append(event, 1);

        assertThatThrownBy(() -> publishingPort.append(event, 2))
                .isInstanceOf(SequenceConflictException.class);
        assertThat(fetchingPort.streamForTap(tapId)).hasSize(1);
    }

    /**
     * Confirms that querying a tap that has no events returns an empty list,
     * not {@code null}.
     */
    @Test
    @DisplayName("Should return empty list for non-existent tap")
    void shouldReturnEmptyListForNonExistentTap() {
        assertThat(fetchingPort.streamForTap("unknown")).isEmpty();
    }

    /**
     * Simulates ten concurrent threads trying to append the first event to a new
     * tap. Exactly one must succeed (the one that obtains the correct sequence
     * number {@code 1}), and the other nine must receive
     * {@link SequenceConflictException}. This tests the optimistic concurrency
     * control of the event store.
     */
    @Test
    @DisplayName("Concurrent appends: only one should succeed, others get conflict")
    void concurrentAppends_shouldAllowOnlyOneSuccess() throws InterruptedException {
        String tapId = "tap-concurrent";
        int threadCount = 2000;
        AtomicReference<Throwable> firstError = new AtomicReference<>();
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger conflictCount = new AtomicInteger(0);
        CountDownLatch startLatch = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(threadCount);

        try (ExecutorService executor = Executors.newFixedThreadPool(threadCount)) {
            for (int i = 0; i < threadCount; i++) {
                // All threads attempt to append the very first event (sequence number 1)
                executor.submit(() -> {
                    try {
                        startLatch.await();
                        TapEvent event = new TapEvent(1L, UUID.randomUUID(), tapId, "OPEN", Instant.now());
                        long expected = 1L; // all expect sequence 1
                        try {
                            publishingPort.append(event, expected);
                            successCount.incrementAndGet();
                        } catch (SequenceConflictException e) {
                            conflictCount.incrementAndGet();
                        }
                    } catch (Throwable t) {
                        firstError.compareAndSet(null, t);
                    } finally {
                        doneLatch.countDown();
                    }
                });
            }
            startLatch.countDown();
            boolean finished = doneLatch.await(5, TimeUnit.SECONDS);
            assertThat(finished).as("All threads completed within timeout").isTrue();
        }

        assertThat(firstError.get()).as("No unexpected errors").isNull();
        assertThat(successCount.get()).as("Number of successful appends").isEqualTo(1);
        assertThat(conflictCount.get()).as("Number of conflicts").isEqualTo(threadCount - 1);

        List<TapEvent> events = fetchingPort.streamForTap(tapId);
        assertThat(events).hasSize(1);
        assertThat(events.getFirst().sequenceNumber()).isEqualTo(1L);
        assertThat(fetchingPort.getCurrentSequenceNumber(tapId)).isEqualTo(1L);
    }
}